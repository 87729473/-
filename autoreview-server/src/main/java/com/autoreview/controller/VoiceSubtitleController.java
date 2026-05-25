package com.autoreview.controller;

import com.autoreview.common.Result;
import com.autoreview.entity.SysConfig;
import com.autoreview.mapper.SysConfigMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * 配音与字幕管理 — 支持 Edge-TTS + 豆包(火山引擎) TTS
 */
@Slf4j
@RestController
@RequestMapping("/api/voice-subtitle")
@RequiredArgsConstructor
public class VoiceSubtitleController {

    private static final String UPLOAD_BASE = "C:/autoreview-uploads";
    private static final String PYTHON_PATH = "C:/Users/ZY/AppData/Local/Programs/Python/Python313/python.exe";
    private static final String EDGE_TTS_PATH = "C:/Users/ZY/AppData/Local/Programs/Python/Python313/Scripts/edge-tts.exe";
    private static final String DOUBAO_TTS_SCRIPT =
        "C:/Users/ZY/AppData/Roaming/TRAE SOLO CN/ModularData/ai-agent/work-mode-projects/6a0af3d53b7d95de25e875ce/autoreview-server/scripts/doubao_tts.py";
    private static final String INDEXTTS_SCRIPT =
        "C:/Users/ZY/AppData/Roaming/TRAE SOLO CN/ModularData/ai-agent/work-mode-projects/6a0af3d53b7d95de25e875ce/autoreview-server/scripts/indextts_tts.py";
    private static final String INDEXTTS_API = "http://127.0.0.1:7866";

    private final SysConfigMapper sysConfigMapper;

    // 豆包 TTS 配置（application.properties 兜底）
    @Value("${doubao.tts.appid:}")
    private String doubaoAppIdDefault;

    @Value("${doubao.tts.token:}")
    private String doubaoTokenDefault;

    @Value("${doubao.tts.cluster:volcano_tts}")
    private String doubaoClusterDefault;

    // 配置键常量
    private static final String DB_KEY_APPID = "doubao.tts.appid";
    private static final String DB_KEY_TOKEN = "doubao.tts.token";
    private static final String DB_KEY_CLUSTER = "doubao.tts.cluster";

    /** 从数据库读取豆包配置（DB优先，fallback到@Value） */
    private String getDoubaoAppId()  { String v = getDbConfig(DB_KEY_APPID);  return !v.isEmpty() ? v : doubaoAppIdDefault; }
    private String getDoubaoToken() { String v = getDbConfig(DB_KEY_TOKEN); return !v.isEmpty() ? v : doubaoTokenDefault; }
    private String getDoubaoCluster(){ String v = getDbConfig(DB_KEY_CLUSTER);return !v.isEmpty() ? v : doubaoClusterDefault; }

    private String getDbConfig(String key) {
        SysConfig config = sysConfigMapper.selectOne(new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, key));
        return config != null && config.getConfigValue() != null ? config.getConfigValue() : "";
    }

    private void setDbConfig(String key, String value) {
        SysConfig config = sysConfigMapper.selectOne(new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, key));
        if (config != null) {
            config.setConfigValue(value);
            sysConfigMapper.updateById(config);
        } else {
            config = new SysConfig();
            config.setConfigKey(key);
            config.setConfigValue(value);
            config.setDescription("豆包TTS配置");
            sysConfigMapper.insert(config);
        }
    }

    // ===== 豆包配置读写 API =====

    @GetMapping("/doubao-config")
    public Result<Map<String, String>> getDoubaoConfig() {
        Map<String, String> config = new LinkedHashMap<>();
        config.put("appid", getDoubaoAppId());
        config.put("token", getDoubaoToken().replaceAll(".(?=.{4})", "*")); // 脱敏
        config.put("tokenFull", getDoubaoToken());
        config.put("cluster", getDoubaoCluster());
        return Result.success(config);
    }

    @PostMapping("/doubao-config")
    public Result<Map<String, String>> saveDoubaoConfig(@RequestBody Map<String, String> body) {
        String appid = body.getOrDefault("appid", "").trim();
        String token = body.getOrDefault("token", "").trim();
        String cluster = body.getOrDefault("cluster", "volcano_tts").trim();

        if (appid.isEmpty() || token.isEmpty()) {
            return Result.error("AppId 和 Token 不能为空");
        }

        setDbConfig(DB_KEY_APPID, appid);
        setDbConfig(DB_KEY_TOKEN, token);
        setDbConfig(DB_KEY_CLUSTER, cluster);

        log.info("豆包TTS配置已保存: appid={} cluster={}", appid, cluster);
        return Result.success(Map.of("status", "ok", "message", "豆包TTS配置已保存"));
    }

    /** 获取当前配音字幕设置（供剪辑流程使用） */
    @GetMapping("/current-settings")
    public Result<Map<String, Object>> getCurrentSettings() {
        Map<String, Object> settings = new LinkedHashMap<>();

        // 配音设置：IndexTTS 优先，其次豆包，最后 Edge
        boolean indexttsReady = checkIndexttsHealth();
        boolean doubaoReady = !getDoubaoAppId().isBlank() && !getDoubaoToken().isBlank();
        if (indexttsReady) {
            settings.put("voice_provider", "indextts");
            settings.put("voice_code", "voice_1"); // 默认佩奇
        } else if (doubaoReady) {
            settings.put("voice_provider", "doubao");
            settings.put("voice_code", "zh_female_vv_mars_bigtts");
        } else {
            settings.put("voice_provider", "edge");
            settings.put("voice_code", "zh-CN-XiaoxiaoNeural");
        }
        settings.put("voice_rate", "+0%");
        settings.put("voice_volume", "+0%");
        settings.put("auto_voice", true);

        // 字幕设置
        settings.put("subtitle_style", 0);
        settings.put("subtitle_font", "Microsoft YaHei");

        return Result.success(settings);
    }

    // ===== TTS 引擎列表 =====
    @GetMapping("/providers")
    public Result<List<Map<String, Object>>> getProviders() {
        boolean doubaoReady = !getDoubaoAppId().isBlank() && !getDoubaoToken().isBlank();
        boolean indexttsReady = checkIndexttsHealth();
        return Result.success(List.of(
            Map.of("id", "edge", "name", "Edge-TTS (免费)", "ready", true, "desc", "微软免费TTS，无需API Key"),
            Map.of("id", "indextts", "name", "IndexTTS (本地)", "ready", indexttsReady,
                   "desc", indexttsReady ? "已连接 http://127.0.0.1:7866" : "未检测到 IndexTTS 服务"),
            Map.of("id", "doubao", "name", "豆包 TTS (火山引擎)", "ready", doubaoReady,
                   "desc", doubaoReady ? "已配置 AppId/Token" : "需要配置 AppId 和 Token")
        ));
    }

    /** 检测 IndexTTS 是否可用 */
    private boolean checkIndexttsHealth() {
        try {
            ProcessBuilder pb = new ProcessBuilder(List.of(PYTHON_PATH, INDEXTTS_SCRIPT, "health", INDEXTTS_API));
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return p.waitFor() == 0 && out.contains("healthy");
        } catch (Exception e) { return false; }
    }

    // ===== 音色列表 =====
    @GetMapping("/voices")
    public Result<List<Map<String, Object>>> getVoices(
            @RequestParam(defaultValue = "edge") String provider) {
        if ("doubao".equals(provider)) {
            return Result.success(getDoubaoVoices());
        }
        if ("indextts".equals(provider)) {
            return Result.success(getIndexttsVoices());
        }
        return Result.success(getEdgeVoices());
    }

    /** 从 IndexTTS API 获取音色列表 */
    private List<Map<String, Object>> getIndexttsVoices() {
        try {
            ProcessBuilder pb = new ProcessBuilder(List.of(PYTHON_PATH, INDEXTTS_SCRIPT, "voices", INDEXTTS_API));
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.waitFor() != 0) return List.of();
            List<Map<String, Object>> result = new ArrayList<>();
            // 简单 JSON 数组解析: [{"id":"xxx","name":"yyy"}, ...]
            String json = out.trim();
            if (json.startsWith("[")) {
                try {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> list = new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, List.class);
                    for (Map<String, Object> v : list) {
                        String name = (String) v.get("name");
                        String id = (String) v.get("id");
                        result.add(Map.of("id", id, "name", name != null ? name : id, "code", id, "cat", "IndexTTS"));
                    }
                } catch (Exception ignored) {}
            }
            return result;
        } catch (Exception e) {
            log.warn("获取 IndexTTS 音色失败: {}", e.getMessage());
            return List.of();
        }
    }

    /** 上传音频到 IndexTTS 创建新音色（Python 一体化：ffmpeg转换 + 上传） */
    @PostMapping("/indextts-upload")
    public Result<Map<String, Object>> indexttsUpload(@RequestParam("file") MultipartFile file,
                                                      @RequestParam(defaultValue = "") String name) {
        try {
            Files.createDirectories(Paths.get(UPLOAD_BASE + "/tts"));
            String prefix = "idx_upload_" + UUID.randomUUID().toString().substring(0, 8);
            String rawPath = UPLOAD_BASE + "/tts/" + prefix
                    + (file.getOriginalFilename() != null && file.getOriginalFilename().contains(".")
                    ? file.getOriginalFilename().substring(file.getOriginalFilename().lastIndexOf("."))
                    : ".wav");
            file.transferTo(new java.io.File(rawPath));

            String voiceName = name;
            if (voiceName.isBlank() && file.getOriginalFilename() != null) {
                voiceName = file.getOriginalFilename().replaceAll("\\.[^.]+$", "");
            }

            ProcessBuilder pb = new ProcessBuilder(
                List.of(PYTHON_PATH, INDEXTTS_SCRIPT, "prepare-upload", INDEXTTS_API, rawPath, voiceName));
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.waitFor() != 0) {
                Files.deleteIfExists(Paths.get(rawPath));
                return Result.error("音色创建失败: " + out.trim());
            }
            Files.deleteIfExists(Paths.get(rawPath));
            log.info("IndexTTS 音色上传成功: {} -> {} | {}", file.getOriginalFilename(), voiceName, out.trim());
            return Result.success(Map.of("status", "ok", "message", "音色 " + voiceName + " 创建成功"));
        } catch (Exception e) {
            log.error("IndexTTS 上传失败", e);
            return Result.error("上传失败: " + e.getMessage());
        }
    }

    /** 删除 IndexTTS 音色 */
    @DeleteMapping("/indextts-voice/{voiceId}")
    public Result<Map<String, Object>> indexttsDelete(@PathVariable String voiceId) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                List.of(PYTHON_PATH, INDEXTTS_SCRIPT, "delete", INDEXTTS_API, voiceId));
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.waitFor() != 0) return Result.error("删除失败: " + out.trim());
            log.info("IndexTTS 音色已删除: {}", voiceId);
            return Result.success(Map.of("status", "ok", "message", "音色已删除"));
        } catch (Exception e) {
            log.error("IndexTTS 删除失败", e);
            return Result.error("删除失败: " + e.getMessage());
        }
    }

    private List<Map<String, Object>> getEdgeVoices() {
        return List.of(
            Map.of("id", 1, "name", "晓晓 (女声)", "code", "zh-CN-XiaoxiaoNeural", "gender", "女", "tag", "温柔亲切"),
            Map.of("id", 0, "name", "云希 (男声)", "code", "zh-CN-YunxiNeural", "gender", "男", "tag", "沉稳大气"),
            Map.of("id", 2, "name", "云健 (AI)", "code", "zh-CN-YunjianNeural", "gender", "AI", "tag", "专业清晰"),
            Map.of("id", 3, "name", "晓伊 (女声)", "code", "zh-CN-XiaoyiNeural", "gender", "女", "tag", "活泼可爱"),
            Map.of("id", 4, "name", "云扬 (男声)", "code", "zh-CN-YunyangNeural", "gender", "男", "tag", "新闻播报"),
            Map.of("id", 5, "name", "晓辰 (女声)", "code", "zh-CN-XiaochenNeural", "gender", "女", "tag", "自然对话")
        );
    }

    private List<Map<String, Object>> getDoubaoVoices() {
        // 仅包含基础授权即可用的通用音色（mars/moon系列，MIX=是）
        // 2.0(uranus)、精品克隆(saturn)、ICL角色扮演 需单独授权，已移除
        return List.of(
            /* ——— 通用场景 ——— */
            Map.of("name", "Vivi", "code", "zh_female_vv_mars_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "爽快思思", "code", "zh_female_shuangkuaisisi_moon_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "灿灿", "code", "zh_female_cancan_mars_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "知性女声", "code", "zh_female_zhixingnvsheng_mars_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "清新女声", "code", "zh_female_qingxinnvsheng_mars_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "甜美桃子", "code", "zh_female_tianmeitaozi_mars_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "邻家女孩", "code", "zh_female_linjianvhai_moon_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "甜美小源", "code", "zh_female_tianmeixiaoyuan_moon_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "清澈梓梓", "code", "zh_female_qingchezizi_moon_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "甜美悦悦", "code", "zh_female_tianmeiyueyue_moon_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "开朗姐姐", "code", "zh_female_kailangjiejie_moon_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "贴心妹妹", "code", "ICL_zh_female_yilin_tob", "gender", "女", "cat", "通用"),

            Map.of("name", "阳光青年", "code", "zh_male_yangguangqingnian_moon_bigtts", "gender", "男", "cat", "通用"),
            Map.of("name", "清爽男大", "code", "zh_male_qingshuangnanda_mars_bigtts", "gender", "男", "cat", "通用"),
            Map.of("name", "渊博小叔", "code", "zh_male_yuanboxiaoshu_moon_bigtts", "gender", "男", "cat", "通用"),
            Map.of("name", "少年梓辛", "code", "zh_male_shaonianzixin_moon_bigtts", "gender", "男", "cat", "通用"),
            Map.of("name", "阳光阿辰", "code", "zh_male_qingyiyuxuan_mars_bigtts", "gender", "男", "cat", "通用"),
            Map.of("name", "温柔小哥", "code", "zh_male_wenrouxiaoge_mars_bigtts", "gender", "男", "cat", "通用"),
            Map.of("name", "解说小明", "code", "zh_male_jieshuoxiaoming_moon_bigtts", "gender", "男", "cat", "通用"),
            Map.of("name", "温暖阿虎", "code", "zh_male_wennuanahu_moon_bigtts", "gender", "男", "cat", "通用"),
            Map.of("name", "邻家男孩", "code", "zh_male_linjiananhai_moon_bigtts", "gender", "男", "cat", "通用"),

            /* ——— 通用场景-单授权 ——— */
            Map.of("name", "亲切女声", "code", "zh_female_qinqienvsheng_moon_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "京腔侃爷", "code", "zh_male_jingqiangkanye_moon_bigtts", "gender", "男", "cat", "通用"),
            Map.of("name", "广州德哥", "code", "zh_male_guozhoudege_moon_bigtts", "gender", "男", "cat", "通用"),
            Map.of("name", "奇妙口技", "code", "zh_male_jijiaozhineng_tob", "gender", "男", "cat", "通用"),
            Map.of("name", "深情男声", "code", "ICL_zh_male_zhengnanyou01_tob", "gender", "男", "cat", "通用"),

            /* ——— 角色扮演 mars/moon基础版本 ——— */
            Map.of("name", "高冷御姐", "code", "zh_female_gaolengyujie_moon_bigtts", "gender", "女", "cat", "角色"),
            Map.of("name", "大方女博", "code", "zh_female_dafangnvbo_mars_bigtts", "gender", "女", "cat", "通用"),
            Map.of("name", "傲娇霸总", "code", "zh_male_aojiaobazong_moon_bigtts", "gender", "男", "cat", "角色"),
            Map.of("name", "魅力女友", "code", "zh_female_meilinvyou_moon_bigtts", "gender", "女", "cat", "角色"),
            Map.of("name", "深夜播客", "code", "zh_male_shenyeboke_moon_bigtts", "gender", "男", "cat", "角色"),
            Map.of("name", "邪魅御姐", "code", "ICL_zh_female_xiangliangya_v1_tob", "gender", "女", "cat", "角色"),
            Map.of("name", "霸道总裁", "code", "ICL_zh_male_badaozongcai_v1_tob", "gender", "男", "cat", "角色"),

            /* ——— 趣味口音 ——— */
            Map.of("name", "北京小爷", "code", "zh_male_beijingxiaoye_moon_bigtts", "gender", "男", "cat", "口音"),
            Map.of("name", "呆萌川妹", "code", "zh_female_daimengchuanmei_moon_bigtts", "gender", "女", "cat", "口音"),
            Map.of("name", "湾湾小何", "code", "zh_female_wanwanxiaohe_moon_bigtts", "gender", "女", "cat", "口音"),
            Map.of("name", "湾区大叔", "code", "zh_female_wanqudashu_moon_bigtts", "gender", "男", "cat", "口音"),

            /* ——— IP仿音（基础版） ——— */
            Map.of("name", "解说男声", "code", "zh_male_jieshuochangsheng_mars_bigtts", "gender", "男", "cat", "IP")
        );
    }

    // ===== 字幕字体列表 =====
    @GetMapping("/subtitle-fonts")
    public Result<List<Map<String, Object>>> getSubtitleFonts() {
        return Result.success(List.of(
            // 黑体系列
            Map.of("id", "msyh",  "name", "微软雅黑",      "family", "Microsoft YaHei", "cat", "黑体", "preview", "科技测评 画质清晰"),
            Map.of("id", "simhei","name", "黑体",           "family", "SimHei",          "cat", "黑体", "preview", "科技测评 画质清晰"),
            Map.of("id", "pingfang","name", "苹方",         "family", "PingFang SC",     "cat", "黑体", "preview", "科技测评 画质清晰"),
            Map.of("id", "noto",  "name", "思源黑体",       "family", "Noto Sans SC",    "cat", "黑体", "preview", "科技测评 画质清晰"),
            Map.of("id", "harmony","name", "HarmonyOS Sans","family", "HarmonyOS Sans SC","cat", "黑体", "preview", "科技测评 画质清晰"),
            // 宋体系列
            Map.of("id", "simsun", "name", "宋体",         "family", "SimSun",          "cat", "宋体", "preview", "古典雅致 文采斐然"),
            Map.of("id", "songti", "name", "思源宋体",      "family", "Noto Serif SC",   "cat", "宋体", "preview", "古典雅致 文采斐然"),
            Map.of("id", "fzsong", "name", "方正书宋",      "family", "FZXiaoBiaoSong-B05S","cat","宋体","preview", "古典雅致 文采斐然"),
            // 楷体系列
            Map.of("id", "kaiti",  "name", "楷体",         "family", "KaiTi",           "cat", "楷体", "preview", "传统书法 韵味悠长"),
            Map.of("id", "stkaiti","name", "华文楷体",      "family", "STKaiti",         "cat", "楷体", "preview", "传统书法 韵味悠长"),
            // 艺术字体
            Map.of("id", "fzyy",   "name", "方正姚体",      "family", "FZYaoTi",         "cat", "艺术", "preview", "个性标题 吸睛夺目"),
            Map.of("id", "hupo",   "name", "琥珀体",        "family", "STHupo",          "cat", "艺术", "preview", "个性标题 吸睛夺目"),
            Map.of("id", "liti",   "name", "隶书",          "family", "LiSu",            "cat", "艺术", "preview", "传统隶变 气质非凡"),
            Map.of("id", "dengxian","name","等线",           "family", "DengXian",        "cat", "黑体", "preview", "清爽简洁 现代风格"),
            // 英文
            Map.of("id", "arial",   "name", "Arial",        "family", "Arial",           "cat", "英文", "preview", "Clean & Modern"),
            Map.of("id", "helvetica","name","Helvetica Neue","family", "Helvetica Neue",  "cat", "英文", "preview", "Clean & Modern"),
            Map.of("id", "roboto",  "name", "Roboto",       "family", "Roboto",          "cat", "英文", "preview", "Clean & Modern")
        ));
    }

    // ===== 字幕样式列表 =====
    @GetMapping("/subtitle-styles")
    public Result<List<Map<String, Object>>> getSubtitleStyles() {
        return Result.success(List.of(
            // 基础常用
            Map.of("id", 0,  "name", "简约白字",   "color", "#FFFFFF", "outline", "#000000", "bgColor", "rgba(0,0,0,0.4)",   "fontSize", "22px", "fontFamily", "Microsoft YaHei", "effect", "描边+半透明底", "previewText", "简约字幕，干净利落"),
            Map.of("id", 1,  "name", "科技青字",   "color", "#00FFCC", "outline", "#003333", "bgColor", "transparent",         "fontSize", "24px", "fontFamily", "Microsoft YaHei", "effect", "发光线框",     "previewText", "科技风格，数据化展示"),
            Map.of("id", 2,  "name", "卡通黄字",   "color", "#FFD700", "outline", "#663300", "bgColor", "rgba(0,0,0,0.3)",   "fontSize", "26px", "fontFamily", "Microsoft YaHei", "effect", "卡通描边",     "previewText", "活泼有趣，能量满满"),
            Map.of("id", 3,  "name", "电影白字",   "color", "#FFFFFF", "outline", "#000000", "bgColor", "transparent",         "fontSize", "20px", "fontFamily", "SimHei",          "effect", "细线描边",     "previewText", "文艺优雅，电影质感"),
            Map.of("id", 4,  "name", "霓虹粉字",   "color", "#FF69B4", "outline", "#000000", "bgColor", "transparent",         "fontSize", "24px", "fontFamily", "Microsoft YaHei", "effect", "霓虹发光",     "previewText", "年轻时尚，个性十足"),
            // 专业风格
            Map.of("id", 5,  "name", "新闻白字",   "color", "#FFFFFF", "outline", "#1a1a1a", "bgColor", "rgba(0,0,0,0.5)",   "fontSize", "20px", "fontFamily", "SimHei",          "effect", "横幅底框",     "previewText", "新闻播报 权威专业"),
            Map.of("id", 6,  "name", "复古金字",   "color", "#FFD700", "outline", "#553800", "bgColor", "transparent",         "fontSize", "24px", "fontFamily", "STKaiti",         "effect", "金属质感",     "previewText", "复古金色 典藏品味"),
            Map.of("id", 7,  "name", "深夜绿字",   "color", "#00FF41", "outline", "#003300", "bgColor", "rgba(0,0,0,0.3)",   "fontSize", "22px", "fontFamily", "FZYaoTi",         "effect", "终端绿光",     "previewText", "黑客帝国 赛博风格"),
            Map.of("id", 8,  "name", "暖橙字幕",   "color", "#FF9800", "outline", "#663300", "bgColor", "rgba(0,0,0,0.35)",  "fontSize", "24px", "fontFamily", "PingFang SC",     "effect", "暖色调描边",   "previewText", "温暖亲切 生活记录"),
            Map.of("id", 9,  "name", "冰蓝字幕",   "color", "#00BFFF", "outline", "#001a33", "bgColor", "transparent",         "fontSize", "22px", "fontFamily", "Noto Sans SC",    "effect", "冰霜描边",     "previewText", "清凉冷感 极简美学"),
            Map.of("id", 10, "name", "黑白硬朗",   "color", "#FFFFFF", "outline", "#000000", "bgColor", "#000000",            "fontSize", "22px", "fontFamily", "DengXian",        "effect", "全黑底白字",   "previewText", "硬朗直白 态度分明"),
            Map.of("id", 11, "name", "少女粉白",   "color", "#FFFFFF", "outline", "#CC3366", "bgColor", "rgba(255,105,180,0.3)","fontSize","24px","fontFamily", "PingFang SC",     "effect", "粉色光晕",     "previewText", "甜美梦幻 少女心"),
            Map.of("id", 12, "name", "极简透明",   "color", "#FFFFFF", "outline", "none",     "bgColor", "transparent",         "fontSize", "20px", "fontFamily", "Helvetica Neue",  "effect", "无描边纯字",   "previewText", "极简留白 透明呼吸"),
            Map.of("id", 13, "name", "手写草书",   "color", "#FFFFFF", "outline", "#000000", "bgColor", "rgba(0,0,0,0.2)",   "fontSize", "26px", "fontFamily", "STKaiti",         "effect", "手写毛笔风",   "previewText", "行云流水 艺术书法"),
            Map.of("id", 14, "name", "抖音白字",   "color", "#FFFFFF", "outline", "#000000", "bgColor", "rgba(0,0,0,0.45)",  "fontSize", "28px", "fontFamily", "Microsoft YaHei", "effect", "粗体大字号",   "previewText", "大字抢眼 短视频风"),
            Map.of("id", 15, "name", "二次元粉",   "color", "#FF80AB", "outline", "#880E4F", "bgColor", "transparent",         "fontSize", "24px", "fontFamily", "FZYaoTi",         "effect", "二次元描边",   "previewText", "二次元 萌系可爱")
        ));
    }

    // ===== 脚本模版 =====
    @GetMapping("/script-templates")
    public Result<List<Map<String, Object>>> getScriptTemplates() {
        return Result.success(List.of(
            Map.of("id", 1, "type", "开箱测评", "title", "开箱测评模版",
                   "content", "大家好，今天为大家带来{产品名}的开箱测评。包装设计简约大气，配件齐全。接下来我们看看它的实际表现。性能方面表现出色，日常使用非常流畅。总的来说，{产品名}是一款值得推荐的产品。感谢观看，我们下期再见！"),
            Map.of("id", 2, "type", "产品介绍", "title", "产品介绍模版",
                   "content", "今天给大家介绍{产品名}，它采用了最新的设计理念，外观时尚大方。核心功能方面，它支持多种模式切换，满足不同场景需求。如果你正在寻找一款高性价比的{品类}，{产品名}绝对值得考虑。"),
            Map.of("id", 3, "type", "功能介绍", "title", "功能介绍模版",
                   "content", "{产品名}到底有哪些过人之处？第一，它拥有出色的性能表现；第二，续航能力让人惊喜；第三，拍照效果堪称一流。这些功能的组合让{产品名}在同价位产品中脱颖而出。"),
            Map.of("id", 4, "type", "对比评测", "title", "对比评测模版",
                   "content", "今天我们来对比{产品名A}和{产品名B}。从外观上看，两者各有千秋。性能方面，{产品名A}略胜一筹。但在续航和拍照上，{产品名B}表现出色。到底选哪个？看完这期视频你就知道了。"),
            Map.of("id", 5, "type", "日常Vlog", "title", "Vlog日常模版",
                   "content", "哈喽大家好，今天又是元气满满的一天！带大家看看我最近入手的{产品名}，用了几天感觉真的不错。接下来我们一起去拍几张样张试试效果。哎呀这张拍得也太好看了吧！喜欢的话记得点赞关注哦～")
        ));
    }

    // ===== SRT 字幕解析 =====
    @PostMapping("/parse-srt")
    public Result<List<Map<String, Object>>> parseSrt(@RequestBody Map<String, String> body) {
        String content = body.get("content");
        if (content == null || content.isBlank()) return Result.error("字幕内容不能为空");
        List<Map<String, Object>> entries = new ArrayList<>();
        String[] blocks = content.trim().split("\\n\\s*\\n");
        for (String block : blocks) {
            block = block.trim();
            if (block.isEmpty()) continue;
            String[] lines = block.split("\\n");
            if (lines.length < 3) continue;
            try {
                int index = Integer.parseInt(lines[0].trim());
                String[] times = lines[1].split("-->");
                String text = String.join(" ", java.util.Arrays.copyOfRange(lines, 2, lines.length)).trim();
                entries.add(Map.of("index", index, "start", times[0].trim(), "end", times[1].trim(), "text", text));
            } catch (Exception ignored) {}
        }
        return Result.success(entries);
    }

    // ===== TTS 试听 =====
    @PostMapping("/tts-preview")
    public Result<Map<String, Object>> ttsPreview(@RequestBody Map<String, String> body) {
        String provider = body.getOrDefault("provider", "edge");
        String voice = body.getOrDefault("voice", "zh-CN-XiaoxiaoNeural");
        String text = body.get("text");
        String rate = body.getOrDefault("rate", "+0%");
        String volume = body.getOrDefault("volume", "+0%");

        if (text == null || text.isBlank()) return Result.error("文本不能为空");

        if ("doubao".equals(provider)) {
            return doubaoTts(voice, text);
        }
        if ("indextts".equals(provider)) {
            return indexttsTts(voice, text);
        }
        return edgeTts(voice, text, rate, volume);
    }

    private Result<Map<String, Object>> edgeTts(String voice, String text, String rate, String volume) {
        try {
            Files.createDirectories(Paths.get(UPLOAD_BASE + "/tts"));
            String id = UUID.randomUUID().toString().substring(0, 8);
            String outFile = UPLOAD_BASE + "/tts/preview_" + id + ".mp3";

            List<String> cmd = new ArrayList<>(List.of(EDGE_TTS_PATH, "--voice", voice, "--text", text, "--write-media", outFile));
            if (!rate.isEmpty() && !"0%".equals(rate)) { cmd.add("--rate"); cmd.add(rate); }
            if (!volume.isEmpty() && !"0%".equals(volume)) { cmd.add("--volume"); cmd.add(volume); }

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            p.getInputStream().transferTo(OutputStream.nullOutputStream());
            if (p.waitFor() != 0) return Result.error("TTS 生成失败");

            return Result.success(Map.of("url", "/uploads/tts/preview_" + id + ".mp3", "provider", "edge"));
        } catch (Exception e) {
            log.error("Edge-TTS 失败", e);
            return Result.error("TTS 生成失败: " + e.getMessage());
        }
    }

    // ===== 豆包 TTS (Python WebSocket) =====
    private Result<Map<String, Object>> doubaoTts(String voice, String text) {
        String appId = getDoubaoAppId();
        String token = getDoubaoToken();
        if (appId.isBlank() || token.isBlank()) {
            return Result.error("豆包 TTS 未配置：请在配音管理中配置 AppId 和 Token");
        }
        try {
            Files.createDirectories(Paths.get(UPLOAD_BASE + "/tts"));
            String id = UUID.randomUUID().toString().substring(0, 8);
            String outFile = UPLOAD_BASE + "/tts/doubao_" + id + ".mp3";

            List<String> cmd = List.of(
                    PYTHON_PATH, DOUBAO_TTS_SCRIPT,
                    outFile, appId, token, getDoubaoCluster(), voice, text
            );

            log.info("执行豆包 TTS: voice={} text={}...", voice, text.substring(0, Math.min(30, text.length())));

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int exitCode = p.waitFor();

            if (exitCode != 0) {
                log.error("豆包 TTS 失败: {}", output);
                return Result.error("豆包 TTS 失败: " + output.trim());
            }

            log.info("豆包 TTS 成功: {}", output.trim());
            return Result.success(Map.of("url", "/uploads/tts/doubao_" + id + ".mp3", "provider", "doubao"));
        } catch (Exception e) {
            log.error("豆包 TTS 异常", e);
            return Result.error("豆包 TTS 失败: " + e.getMessage());
        }
    }

    // ===== IndexTTS (本地语音克隆) =====
    private Result<Map<String, Object>> indexttsTts(String voiceId, String text) {
        try {
            Files.createDirectories(Paths.get(UPLOAD_BASE + "/tts"));
            String id = UUID.randomUUID().toString().substring(0, 8);
            String outFile = UPLOAD_BASE + "/tts/index_" + id + ".wav";

            List<String> cmd = List.of(PYTHON_PATH, INDEXTTS_SCRIPT, "generate", outFile, INDEXTTS_API, voiceId, text, "1.0");
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (p.waitFor() != 0) return Result.error("IndexTTS 生成失败: " + output.trim());

            // WAV → MP3 转换
            String mp3File = UPLOAD_BASE + "/tts/index_" + id + ".mp3";
            new ProcessBuilder(List.of("C:/Users/ZY/AppData/Roaming/TRAE SOLO CN/ModularData/ai-agent/vm/tools/app/ffmpeg/ffmpeg.exe",
                    "-y", "-i", outFile, "-c:a", "libmp3lame", "-b:a", "192k", mp3File))
                    .redirectErrorStream(true).start().waitFor();

            return Result.success(Map.of("url", "/uploads/tts/index_" + id + ".mp3", "provider", "indextts"));
        } catch (Exception e) {
            log.error("IndexTTS 异常", e);
            return Result.error("IndexTTS 失败: " + e.getMessage());
        }
    }
}
