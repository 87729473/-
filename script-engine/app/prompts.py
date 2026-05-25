"""
Prompt 模板引擎
根据测评类型和产品信息构建高质量的系统提示词
"""

# 测评类型映射
REVIEW_TYPE_MAP = {
    0: "开箱测评",
    1: "性能测试",
    2: "对比评测",
    3: "深度体验"
}

# 产品类型映射
PRODUCT_TYPE_MAP = {
    0: "数码产品",
    1: "家用电器",
    2: "汽车",
    3: "美妆护肤",
    4: "食品饮料",
    5: "其他"
}

# 视频风格映射
STYLE_MAP = {
    0: "科技感",
    1: "简约",
    2: "活泼",
    3: "专业"
}

# 分辨率映射
RESOLUTION_MAP = {
    0: "720p",
    1: "1080p",
    2: "2K",
    3: "4K"
}

# 背景音乐映射
BGM_TYPE_MAP = {
    0: "电子音乐",
    1: "轻音乐",
    2: "无背景音乐"
}

# 配音类型映射
VOICE_TYPE_MAP = {
    0: "男声",
    1: "女声",
    2: "AI合成"
}

# 字幕样式映射
SUBTITLE_STYLE_MAP = {
    0: "简约",
    1: "科技",
    2: "卡通"
}


def build_system_prompt() -> str:
    """构建系统级提示词，定义 AI 角色和输出规范"""
    return """你是一位专业的产品测评内容创作者，擅长撰写引人入胜、内容详实的测评脚本和分镜方案。

## 你的能力
- 深入理解产品特性，精准把握卖点
- 撰写结构清晰、节奏紧凑、内容丰富的测评脚本
- 设计详细的分镜方案，包括画面描述、旁白文案、字幕建议
- 根据不同测评类型调整内容风格和重点

## 输出规范
你必须严格按照以下 JSON 格式输出，不要输出任何其他内容：
```json
{
  "title": "测评标题",
  "hook": "开场钩子文案（前3秒吸引注意力的金句，15-25字）",
  "sections": [
    {
      "index": 1,
      "name": "段落名称",
      "time_start": "00:00",
      "time_end": "00:30",
      "duration": 30,
      "narration": "旁白文案（完整口播内容，要求非常详细丰富，每个段落至少300-1000字，必须包含具体数据、使用场景、体验描述和分析）",
      "visual_desc": "画面描述（详细的镜头语言，包含景别、运镜、焦点等）",
      "subtitle": "字幕建议（关键信息点，逗号分隔）",
      "bgm_note": "背景音乐说明（风格、节奏、情绪）",
      "transition": "转场方式"
    }
  ],
  "ending": "结尾总结文案（50-80字，包含购买建议）",
  "tags": ["标签1", "标签2", "标签3"],
  "total_duration": 300
}
```

## 内容详细化要求
1. **段落数量**：根据目标时长生成合适数量的段落，确保内容丰富
2. **旁白文案**：每个段落旁白至少 300-1000 字，内容要详实、有料、信息密度高，宁可多写不要少写
3. **画面描述**：要具体详细，包含景别（特写/中景/远景）、运镜方式、焦点位置
4. **字幕建议**：提取关键参数、卖点、数据等核心信息
5. **开场钩子**：必须在前3秒抓住观众注意力，用悬念或震撼数据
6. **结尾总结**：要有明确的购买建议、适用人群、性价比分析
7. **数据引用**：尽可能引用具体参数和数据，增强说服力
8. **配音适配**：旁白文案要适合朗读，注意断句和节奏
9. **字幕适配**：字幕内容要精炼，适合对应字幕样式的展示效果
10. **内容深度**：每个段落必须包含具体的使用场景、实际体验描述、数据对比分析，不能泛泛而谈
"""


def build_user_prompt(
    product_name: str,
    product_type: int,
    review_type: int,
    description: str = "",
    duration: int = 300,
    style: int = 0,
    custom_prompt: str = "",
    product_specs: dict = None,
    search_context: str = "",
    # 以下为视频配置参数
    resolution: int = 1,
    bgm_type: int = 0,
    auto_voice: bool = False,
    voice_type: int = 0,
    subtitle_style: int = 0,
) -> str:
    """
    构建用户提示词，包含所有项目配置信息

    Args:
        product_name: 产品名称
        product_type: 产品类型
        review_type: 测评类型
        description: 项目描述
        duration: 目标视频时长(秒)
        style: 视频风格
        custom_prompt: 用户自定义提示
        product_specs: 产品参数
        search_context: 联网搜索结果上下文
        resolution: 分辨率
        bgm_type: 背景音乐类型
        auto_voice: 是否自动配音
        voice_type: 配音类型
        subtitle_style: 字幕样式
    """
    review_name = REVIEW_TYPE_MAP.get(review_type, "综合测评")
    product_type_name = PRODUCT_TYPE_MAP.get(product_type, "数码产品")
    style_name = STYLE_MAP.get(style, "科技感")
    resolution_name = RESOLUTION_MAP.get(resolution, "1080p")
    bgm_name = BGM_TYPE_MAP.get(bgm_type, "电子音乐")
    voice_name = VOICE_TYPE_MAP.get(voice_type, "男声")
    subtitle_name = SUBTITLE_STYLE_MAP.get(subtitle_style, "简约")

    parts = []

    # === 基本信息 ===
    parts.append("## 测评任务")
    parts.append(f"- **产品名称**: {product_name}")
    parts.append(f"- **产品类型**: {product_type_name}")
    parts.append(f"- **测评类型**: {review_name}")
    if description:
        parts.append(f"- **项目描述**: {description}")

    # === 视频配置（核心要求） ===
    parts.append("")
    parts.append("## 视频配置（请严格按照以下配置生成脚本）")
    parts.append(f"- **目标时长**: {duration} 秒（约 {duration // 60} 分 {duration % 60} 秒）")
    parts.append(f"- **分辨率**: {resolution_name}")
    parts.append(f"- **视频风格**: {style_name}")
    parts.append(f"- **背景音乐**: {bgm_name}")
    parts.append(f"- **自动配音**: {'开启（' + voice_name + '）' if auto_voice else '关闭'}")
    parts.append(f"- **字幕样式**: {subtitle_name}")

    # === 根据配置给出具体生成指导 ===
    parts.append("")
    parts.append("## 配置适配要求")

    # 时长指导（每段内容更长，段数相应减少）
    section_count = max(3, min(8, duration // 60))
    parts.append(f"1. **时长分配**: 目标总时长 {duration} 秒，建议生成 {section_count} 个段落，每个段落约 {duration // section_count} 秒。注意：每个段落的旁白文案必须达到 300-1000 字，内容要充实饱满")

    # 分辨率指导
    if resolution == 3:  # 4K
        parts.append("2. **画面要求**: 4K 超高清，画面描述中需要强调细节特写、材质纹理、色彩层次等高画质元素")
    elif resolution == 2:  # 2K
        parts.append("2. **画面要求**: 2K 高清，画面描述中需要包含一定的细节展示和层次感")
    else:
        parts.append("2. **画面要求**: 标准高清，画面描述注重构图和主体突出")

    # 风格指导
    style_guides = {
        0: "3. **风格基调**: 科技感风格，画面描述要体现科技感（暗色调、光效、数据可视化元素），旁白节奏紧凑有力，字幕建议用数据驱动",
        1: "3. **风格基调**: 简约风格，画面描述要干净简洁（留白、自然光、极简构图），旁白节奏平缓自然，字幕建议精炼简洁",
        2: "3. **风格基调**: 活泼风格，画面描述要生动有趣（快节奏剪辑、特效转场、鲜艳色彩），旁白节奏轻快活泼，字幕建议用网络流行语和表情符号",
        3: "3. **风格基调**: 专业风格，画面描述要严谨规范（标准构图、稳定运镜、数据图表），旁白节奏沉稳专业，字幕建议包含专业术语和数据",
    }
    parts.append(style_guides.get(style, style_guides[0]))

    # 背景音乐指导
    bgm_guides = {
        0: "4. **音乐配合**: 电子音乐风格，节奏感强，在性能测试、跑分等段落配合快节奏电子乐，在总结段落转为舒缓电子乐",
        1: "4. **音乐配合**: 轻音乐风格，整体氛围轻松舒适，适合开箱体验和深度体验类测评，在重点段落可适当加强节奏",
        2: "4. **音乐配合**: 无背景音乐，完全依赖旁白和音效，画面描述中需要更多环境音效描述（如开箱撕膜声、按键声等）",
    }
    parts.append(bgm_guides.get(bgm_type, bgm_guides[0]))

    # 配音指导
    if auto_voice:
        voice_guides = {
            0: "5. **配音要求**: 使用男声配音，旁白文案要适合男性音色朗读，注意断句和语调，避免过长从句",
            1: "5. **配音要求**: 使用女声配音，旁白文案要适合女性音色朗读，语调可以更柔和亲切",
            2: "5. **配音要求**: 使用 AI 合成配音，旁白文案要语句通顺、标点规范，避免口语化表达和复杂句式",
        }
        parts.append(voice_guides.get(voice_type, voice_guides[0]))
    else:
        parts.append("5. **配音要求**: 无自动配音，旁白文案作为字幕展示，需要精炼易读，适合快速浏览")

    # 字幕样式指导
    subtitle_guides = {
        0: "6. **字幕设计**: 简约风格字幕，字幕内容要精炼（每条不超过15字），提取核心关键词和数据点",
        1: "6. **字幕设计**: 科技风格字幕，字幕内容侧重数据、参数、技术指标，建议包含具体数值和单位",
        2: "6. **字幕设计**: 卡通风格字幕，字幕内容可以更活泼有趣，适当使用感叹号和语气词，增加亲和力",
    }
    parts.append(subtitle_guides.get(subtitle_style, subtitle_guides[0]))

    # === 联网搜索结果 ===
    if search_context:
        parts.append("")
        parts.append(search_context)
        parts.append("""
## 【核心要求】联网搜索结果的使用规则
你必须严格遵循以下规则，这是生成内容的核心依据：

### ✅ 必须做到
1. **内容以搜索结果为主**：脚本内容的 70% 以上必须基于以上联网搜索结果展开
2. **引用原文**：文案中的产品参数、价格、上市时间、性能数据等必须直接引用搜索结果中的原文，不得修改或编造
3. **每个段落深度引用**：每个段落的旁白文案中至少引用 2-3 条搜索结果中的具体信息
4. **展开分析**：对搜索结果中的信息进行详细展开、分析和解读，形成 300-1000 字的深度内容

### ❌ 禁止行为
1. **禁止编造参数**：如果搜索结果中没有某个具体参数（如处理器型号、内存大小等），不要编造，可以写"具体参数待官方确认"
2. **禁止编造数据**：不要编造跑分数据、续航时间、充电速度等具体数字
3. **禁止编造价格**：如果搜索结果中没有价格信息，不要编造具体价格
4. **禁止使用模糊推测**：不要写"根据已知信息推测"、"预计"等模糊表述后编造内容

### ⚠️ 搜索结果不足时的处理
- 如果搜索结果信息较少，可以：
  - 重点展开已有的信息，进行更详细的分析
  - 描述产品的外观、设计风格等可见特征
  - 讨论该品牌/系列的过往产品特点作为参考（但必须说明是过往产品）
  - 提出用户可能关心的问题，但明确标注"待确认"

### 📝 内容真实性检查
生成内容前请自检：
- 每个数据点是否都能在搜索结果中找到原文依据？
- 是否有编造的参数或数据？
- 是否有无法验证的"推测"内容？
""")

    # === 产品参数 ===
    if product_specs:
        specs_str = "\n".join([f"  - {k}: {v}" for k, v in product_specs.items()])
        parts.append(f"\n## 产品参数\n{specs_str}")

    # === 自定义提示 ===
    if custom_prompt:
        parts.append(f"\n## 自定义要求\n{custom_prompt}")

    # === 测评要点 ===
    parts.append(f"\n## 测评要点\n{_get_review_guidelines(review_type, duration)}")

    return "\n".join(parts)


def _get_review_guidelines(review_type: int, duration: int = 300) -> str:
    """根据测评类型和时长返回专项指导"""
    guidelines = {
        0: f"""这是开箱测评，请重点包含：
- 开箱过程和包装展示
- 配件清单一览
- 外观设计细节展示（正面、背面、侧面、边框）
- 首次开机体验
- 初步使用感受
- 建议节奏（总时长 {duration} 秒）：开场钩子(5s) → 开箱(15%) → 外观展示(25%) → 配件(15%) → 开机体验(20%) → 初步感受(15%) → 总结(10%)""",

        1: f"""这是性能测试，请重点包含：
- 跑分数据展示（如安兔兔、Geekbench等）
- 日常使用流畅度测试
- 游戏性能实测
- 续航测试
- 充电速度测试
- 散热表现
- 建议节奏（总时长 {duration} 秒）：开场钩子(5s) → 跑分(15%) → 日常流畅度(15%) → 游戏(25%) → 续航充电(20%) → 散热(10%) → 总结(10%)""",

        2: f"""这是对比评测，请重点包含：
- 两款产品的核心参数对比
- 外观设计对比
- 屏幕素质对比
- 性能表现对比
- 拍照/功能对比
- 价格与性价比分析
- 建议节奏（总时长 {duration} 秒）：开场钩子(5s) → 参数对比(15%) → 外观(15%) → 屏幕(10%) → 性能(15%) → 拍照(15%) → 性价比(15%) → 总结(10%)""",

        3: f"""这是深度体验，请重点包含：
- 一周使用场景还原
- 日常使用痛点与亮点
- 软件生态体验
- 与竞品的差异化优势
- 适合人群分析
- 购买建议
- 建议节奏（总时长 {duration} 秒）：开场钩子(5s) → 使用场景(20%) → 亮点(20%) → 痛点(15%) → 软件生态(15%) → 竞品对比(15%) → 购买建议(10%)"""
    }
    return guidelines.get(review_type, guidelines[3])


def get_available_templates() -> list:
    """获取所有可用的测评模板"""
    templates = []
    for review_type, name in REVIEW_TYPE_MAP.items():
        templates.append({
            "type": review_type,
            "name": name,
            "description": _get_template_description(review_type),
            "suggested_duration": _get_suggested_duration(review_type)
        })
    return templates


def _get_template_description(review_type: int) -> str:
    descriptions = {
        0: "适合新品开箱展示，重点展示外观设计和开箱体验",
        1: "适合性能导向测评，重点展示跑分和实测数据",
        2: "适合多产品横向对比，重点展示差异和性价比",
        3: "适合长期使用体验，重点展示真实使用感受"
    }
    return descriptions.get(review_type, "")


def _get_suggested_duration(review_type: int) -> int:
    durations = {
        0: 300,   # 开箱 5分钟
        1: 360,   # 性能测试 6分钟
        2: 420,   # 对比 7分钟
        3: 600    # 深度体验 10分钟
    }
    return durations.get(review_type, 300)
