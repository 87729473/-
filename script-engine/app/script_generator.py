"""
脚本生成核心逻辑
组装 Prompt → 调用 LLM → 解析结果 → 生成分镜数据
"""
import json
from typing import Optional
from loguru import logger
from .prompts import build_system_prompt, build_user_prompt, REVIEW_TYPE_MAP
from .llm_service import get_llm_service, LLMService
from .web_search_service import get_search_service
import threading
import time


class ScriptGenerator:
    """测评脚本生成器"""

    def __init__(self):
        self.llm = get_llm_service()
        self.search_service = get_search_service()
        self._progress_callback = None

    def set_progress_callback(self, callback):
        """设置进度回调函数 callback(phase, percent, message, detail)"""
        self._progress_callback = callback

    def _report_progress(self, phase: str, percent: int, message: str, detail: str = ""):
        """上报进度"""
        if self._progress_callback:
            self._progress_callback(phase, percent, message, detail)
        logger.info(f"[进度] {phase}: {percent}% - {message}")

    def generate(
        self,
        project_id: int,
        product_name: str,
        product_type: int,
        review_type: int,
        description: str = "",
        duration: int = 300,
        style: int = 0,
        custom_prompt: str = "",
        product_specs: dict = None,
        enable_search: bool = False,
        search_platforms: list = None,
        llm_base_url: str = None,
        llm_model: str = None,
        llm_api_key: str = None,
        config_params: dict = None,
    ) -> dict:
        """
        生成测评脚本和分镜数据

        Args:
            project_id: 项目ID
            product_name: 产品名称
            product_type: 产品类型
            review_type: 测评类型
            description: 项目描述
            duration: 目标视频时长(秒)
            style: 视频风格
            custom_prompt: 自定义提示
            product_specs: 产品参数
            config_params: 完整的视频配置参数（从前端 configParams 传入）

        Returns:
            包含 script_content 和 storyboard_data 的字典
        """
        # 合并 config_params（优先使用 config_params 中的值）
        if config_params is None:
            config_params = {}
        duration = config_params.get("duration", duration)
        style = config_params.get("style", style)

        logger.info(
            f"开始生成脚本: project_id={project_id}, "
            f"product={product_name}, review_type={REVIEW_TYPE_MAP.get(review_type, 'unknown')}, "
            f"duration={duration}, style={style}, "
            f"resolution={config_params.get('resolution')}, "
            f"bgmType={config_params.get('bgmType')}, "
            f"autoVoice={config_params.get('autoVoice')}, "
            f"subtitleStyle={config_params.get('subtitleStyle')}"
        )

        # 1. 联网搜索（如果启用）
        search_context = ""
        search_references = []
        if enable_search:
            logger.info(f"开始联网搜索: product={product_name}")
            self._report_progress("searching", 10, "正在搜索产品信息...", f"搜索 {product_name} 的最新资料")
            search_context, search_references = self.search_service.search_product_info(product_name, review_type, platforms=search_platforms)
            if search_context:
                logger.info(f"联网搜索完成，获取到实时信息")
                self._report_progress("search_done", 18, "搜索完成，获取到实时信息", f"搜索到 {len(search_context)} 条内容")
            else:
                logger.warning(f"联网搜索未获取到结果")
                self._report_progress("search_done", 18, "搜索完成（无结果）", "所有搜索平台均未返回结果")
                # 搜索无结果时抛出异常，避免 LLM 编造不真实内容
                raise ValueError(
                    "联网搜索未获取到任何结果，无法生成基于真实数据的脚本。"
                    "可能原因：搜索服务被临时限制。请稍后重试，或尝试更换产品名称。"
                )
        else:
            self._report_progress("skip_search", 8, "跳过联网搜索", "")
        
        self._report_progress("building_prompt", 20, "正在构建提示词...", "准备 AI 生成所需的指令")

        # 2. 构建 Prompt（包含搜索结果和完整视频配置）
        system_prompt = build_system_prompt()
        user_prompt = build_user_prompt(
            product_name=product_name,
            product_type=product_type,
            review_type=review_type,
            description=description,
            duration=duration,
            style=style,
            custom_prompt=custom_prompt,
            product_specs=product_specs,
            search_context=search_context,
            # 视频配置参数
            resolution=config_params.get("resolution", 1),
            bgm_type=config_params.get("bgmType", 0),
            auto_voice=config_params.get("autoVoice", False),
            voice_type=config_params.get("voiceType", 0),
            subtitle_style=config_params.get("subtitleStyle", 0),
        )

        logger.debug(f"系统提示词长度: {len(system_prompt)} 字符")
        logger.debug(f"用户提示词长度: {len(user_prompt)} 字符")

        # 动态切换 LLM 实例（用于使用本地大模型）
        if llm_base_url:
            logger.info(f"使用动态 LLM 配置: base_url={llm_base_url}, model={llm_model}")
            self._report_progress("config_llm", 22, "配置 LLM 服务...", f"模型: {llm_model}")
            self.llm = LLMService.create_with_config(
                base_url=llm_base_url,
                model=llm_model or "default",
                api_key=llm_api_key or "not-needed",
                max_tokens=4096,  # 本地模型限制输出长度以加速生成
                timeout=300,      # 本地模型推理较慢，给更长的超时
            )

        # 2. 调用 LLM 生成
        self._report_progress("calling_llm", 30, "正在调用 AI 生成脚本...", "AI 正在处理中，请耐心等待")
        script_data = self.llm.generate_script_json(system_prompt, user_prompt)
        self._report_progress("llm_done", 70, "AI 生成完成", "正在解析和整理结果")

        # 3. 后处理：校验和补全
        self._report_progress("post_process", 75, "正在校验和补全脚本...", "检查必填字段")
        script_data = self._post_process(script_data, product_name, duration)

        # 4. 生成脚本内容（用于前端展示）
        self._report_progress("build_content", 80, "正在生成脚本内容...", "构建前端展示数据")
        script_content = self._build_script_content(script_data)

        # 5. 生成分镜数据（用于剪辑引擎）
        self._report_progress("build_storyboard", 82, "正在生成分镜数据...", "构建剪辑引擎数据")
        storyboard_data = self._build_storyboard_data(script_data, style)

        result = {
            "project_id": project_id,
            "script_content": script_content,
            "storyboard_data": storyboard_data,
            "search_references": search_references
        }

        logger.info(
            f"脚本生成完成: project_id={project_id}, "
            f"sections={len(script_data.get('sections', []))}, "
            f"title={script_data.get('title', '')}"
        )

        return result

    def _post_process(self, script_data: dict, product_name: str, target_duration: int) -> dict:
        """
        后处理：校验必填字段，补全缺失数据
        """
        # 确保 title 存在
        if not script_data.get("title"):
            script_data["title"] = f"{product_name} 测评"

        # 确保 hook 存在
        if not script_data.get("hook"):
            script_data["hook"] = f"今天我们来测评一下 {product_name}，看看它到底值不值得买！"

        # 确保 ending 存在
        if not script_data.get("ending"):
            script_data["ending"] = f"以上就是 {product_name} 的全部测评内容，希望对你有帮助！"

        # 确保 sections 存在且非空
        sections = script_data.get("sections", [])
        if not sections:
            sections = self._generate_fallback_sections(product_name, target_duration)
            script_data["sections"] = sections

        # 校验每个 section 的必填字段
        for i, section in enumerate(sections):
            section.setdefault("index", i + 1)
            section.setdefault("name", f"段落 {i + 1}")
            # 兼容多种字段名：LLM 可能返回 narration/content/text
            if not section.get("narration"):
                section["narration"] = section.get("content") or section.get("text") or ""
            section.setdefault("visual_desc", "产品展示画面")
            section.setdefault("subtitle", "")
            section.setdefault("bgm_note", "背景音乐")
            section.setdefault("transition", "淡入淡出")
            section.setdefault("duration", 30)

            # 补全时间
            if not section.get("time_start") or not section.get("time_end"):
                start_sec = sum(s.get("duration", 30) for s in sections[:i])
                end_sec = start_sec + section["duration"]
                section["time_start"] = self._seconds_to_time(start_sec)
                section["time_end"] = self._seconds_to_time(end_sec)

        # 确保 tags 存在
        if not script_data.get("tags"):
            script_data["tags"] = [product_name, "测评"]

        # 计算总时长
        total = sum(s.get("duration", 30) for s in sections)
        script_data["total_duration"] = total

        return script_data

    def _build_script_content(self, script_data: dict) -> dict:
        """
        构建前端展示用的脚本内容

        Returns:
            {
                "title": "...",
                "hook": "...",
                "customPrompt": null,
                "sections": [
                    {"time": "00:00-00:30", "content": "旁白文案"},
                    ...
                ]
            }
        """
        sections = []
        for i, s in enumerate(script_data.get("sections", [])):
            # 兼容多种字段名：narration, content, text
            narration = s.get("narration") or s.get("content") or s.get("text") or ""
            if not narration:
                logger.warning(f"段落 {i+1} 缺少旁白内容，字段: {list(s.keys())}")
            sections.append({
                "time": f"{s.get('time_start', '00:00')}-{s.get('time_end', '00:30')}",
                "content": narration,
                "name": s.get("name", "")
            })

        return {
            "title": script_data.get("title", ""),
            "hook": script_data.get("hook", ""),
            "ending": script_data.get("ending", ""),
            "sections": sections,
            "tags": script_data.get("tags", []),
            "total_duration": script_data.get("total_duration", 0)
        }

    def _build_storyboard_data(self, script_data: dict, style: int) -> dict:
        """
        构建剪辑引擎用的分镜数据

        Returns:
            {
                "title": "...",
                "total_duration": 300,
                "style": 0,
                "shots": [
                    {
                        "index": 1,
                        "name": "段落名称",
                        "time_start": 0,
                        "time_end": 30,
                        "duration": 30,
                        "narration": "旁白",
                        "visual_desc": "画面描述",
                        "subtitle": "字幕",
                        "bgm_note": "音乐说明",
                        "transition": "转场方式",
                        "source_type": "video",  // video/image/text
                        "source_hint": "素材提示"
                    },
                    ...
                ]
            }
        """
        shots = []
        for s in script_data.get("sections", []):
            # 解析时间
            time_start = self._time_to_seconds(s.get("time_start", "00:00"))
            time_end = self._time_to_seconds(s.get("time_end", "00:30"))

            # 推断素材类型
            source_type, source_hint = self._infer_source_type(s)

            shots.append({
                "index": s.get("index", len(shots) + 1),
                "name": s.get("name", ""),
                "time_start": time_start,
                "time_end": time_end,
                "duration": s.get("duration", time_end - time_start),
                "narration": s.get("narration", ""),
                "visual_desc": s.get("visual_desc", ""),
                "subtitle": s.get("subtitle", ""),
                "bgm_note": s.get("bgm_note", ""),
                "transition": s.get("transition", "cut"),
                "source_type": source_type,
                "source_hint": source_hint
            })

        return {
            "title": script_data.get("title", ""),
            "total_duration": script_data.get("total_duration", 0),
            "style": style,
            "shots": shots
        }

    def _infer_source_type(self, section: dict) -> tuple:
        """根据段落内容推断素材类型和提示"""
        narration = section.get("narration", "").lower()
        visual = section.get("visual_desc", "").lower()
        text = narration + " " + visual

        # 包含特定关键词推断为图片类
        image_keywords = ["截图", "对比图", "参数表", "表格", "样张", "海报", "包装盒"]
        for kw in image_keywords:
            if kw in text:
                return ("image", f"需要{kw}素材")

        # 包含特定关键词推断为文字类
        text_keywords = ["总结", "结论", "评分", "价格", "性价比"]
        for kw in text_keywords:
            if kw in text:
                return ("text", f"需要制作{kw}画面")

        # 默认为视频类
        return ("video", "需要产品展示/操作录屏素材")

    def _generate_fallback_sections(self, product_name: str, duration: int) -> list:
        """生成兜底段落（LLM 返回异常时使用）"""
        section_duration = max(30, duration // 6)
        return [
            {
                "index": 1,
                "name": "开场介绍",
                "time_start": "00:00",
                "time_end": self._seconds_to_time(section_duration),
                "duration": section_duration,
                "narration": f"大家好，今天我们来测评一下{product_name}。",
                "visual_desc": "产品全景展示",
                "subtitle": f"{product_name} 测评",
                "bgm_note": "轻快背景音乐",
                "transition": "淡入"
            },
            {
                "index": 2,
                "name": "外观展示",
                "time_start": self._seconds_to_time(section_duration),
                "time_end": self._seconds_to_time(section_duration * 2),
                "duration": section_duration,
                "narration": f"先来看看{product_name}的外观设计。",
                "visual_desc": "产品外观多角度展示",
                "subtitle": "外观设计",
                "bgm_note": "背景音乐继续",
                "transition": "切换"
            },
            {
                "index": 3,
                "name": "核心功能",
                "time_start": self._seconds_to_time(section_duration * 2),
                "time_end": self._seconds_to_time(section_duration * 3),
                "duration": section_duration,
                "narration": f"接下来看看{product_name}的核心功能表现。",
                "visual_desc": "功能演示画面",
                "subtitle": "核心功能",
                "bgm_note": "节奏加快",
                "transition": "切换"
            },
            {
                "index": 4,
                "name": "性能测试",
                "time_start": self._seconds_to_time(section_duration * 3),
                "time_end": self._seconds_to_time(section_duration * 4),
                "duration": section_duration,
                "narration": f"我们跑一下{product_name}的性能测试。",
                "visual_desc": "跑分/测试画面",
                "subtitle": "性能数据",
                "bgm_note": "紧张感音乐",
                "transition": "切换"
            },
            {
                "index": 5,
                "name": "优缺点总结",
                "time_start": self._seconds_to_time(section_duration * 4),
                "time_end": self._seconds_to_time(section_duration * 5),
                "duration": section_duration,
                "narration": f"总结一下{product_name}的优缺点。",
                "visual_desc": "优缺点列表展示",
                "subtitle": "优缺点",
                "bgm_note": "平缓音乐",
                "transition": "切换"
            },
            {
                "index": 6,
                "name": "购买建议",
                "time_start": self._seconds_to_time(section_duration * 5),
                "time_end": self._seconds_to_time(duration),
                "duration": duration - section_duration * 5,
                "narration": f"最后给出{product_name}的购买建议。",
                "visual_desc": "总结画面",
                "subtitle": "购买建议",
                "bgm_note": "结束音乐",
                "transition": "淡出"
            }
        ]

    @staticmethod
    def _seconds_to_time(seconds: int) -> str:
        """秒数转时间字符串 MM:SS"""
        minutes = seconds // 60
        secs = seconds % 60
        return f"{minutes:02d}:{secs:02d}"

    @staticmethod
    def _time_to_seconds(time_str: str) -> int:
        """时间字符串 MM:SS 转秒数"""
        try:
            parts = time_str.strip().split(":")
            if len(parts) == 2:
                return int(parts[0]) * 60 + int(parts[1])
            elif len(parts) == 3:
                return int(parts[0]) * 3600 + int(parts[1]) * 60 + int(parts[2])
        except (ValueError, IndexError):
            pass
        return 0


# 全局单例
_generator: Optional[ScriptGenerator] = None


def get_script_generator() -> ScriptGenerator:
    """获取脚本生成器单例"""
    global _generator
    if _generator is None:
        _generator = ScriptGenerator()
    return _generator
