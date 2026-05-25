package com.autoreview.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.autoreview.entity.SysConfig;
import com.autoreview.mapper.SysConfigMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 视频处理服务 - 智能剪辑 + Edge-TTS配音 + 字幕渲染
 * 核心逻辑：先TTS配音 → 测实际时长 → 用实际时长剪视频+做字幕，确保音画同步
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VideoProcessService {

    @Value("${app.upload.path:C:/autoreview-uploads}")
    private String uploadBasePath;

    private static final String FFMPEG_PATH = "C:/Users/ZY/AppData/Roaming/TRAE SOLO CN/ModularData/ai-agent/vm/tools/app/ffmpeg/ffmpeg.exe";
    private static final String FFPROBE_PATH = "C:/Users/ZY/AppData/Roaming/TRAE SOLO CN/ModularData/ai-agent/vm/tools/app/ffmpeg/ffprobe.exe";
    private static final String PYTHON_PATH = "C:/Users/ZY/AppData/Local/Programs/Python/Python313/python.exe";
    private static final String EDGE_TTS_PATH = "C:/Users/ZY/AppData/Local/Programs/Python/Python313/Scripts/edge-tts.exe";
    private static final String DOUBAO_TTS_SCRIPT =
        "C:/Users/ZY/AppData/Roaming/TRAE SOLO CN/ModularData/ai-agent/work-mode-projects/6a0af3d53b7d95de25e875ce/autoreview-server/scripts/doubao_tts.py";
    private static final String INDEXTTS_SCRIPT =
        "C:/Users/ZY/AppData/Roaming/TRAE SOLO CN/ModularData/ai-agent/work-mode-projects/6a0af3d53b7d95de25e875ce/autoreview-server/scripts/indextts_tts.py";
    private static final String INDEXTTS_API = "http://127.0.0.1:7866";

    private final SysConfigMapper sysConfigMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, ProcessTask> taskMap = new ConcurrentHashMap<>();

    private static final Map<Integer, String> VOICE_MAP = Map.of(
            0, "zh-CN-YunxiNeural",
            1, "zh-CN-XiaoxiaoNeural",
            2, "zh-CN-YunjianNeural"
    );

    private static final Pattern NARRATION_PATTERN = Pattern.compile("旁白[：:]([^\\[\\n]+)");

    public Map<String, Object> createTask(Map<String, Object> request) {
        String taskId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        ProcessTask task = new ProcessTask();
        task.setTaskId(taskId);
        task.setStatus("processing");
        task.setProgress(0);
        task.setMessage("正在初始化...");
        task.setStage("init");
        parseParams(task, request);
        taskMap.put(taskId, task);
        new Thread(() -> executeFullPipeline(task)).start();
        return buildResult(task);
    }

    public Map<String, Object> getTaskStatus(String taskId) {
        ProcessTask task = taskMap.get(taskId);
        if (task == null) return null;
        return buildResult(task);
    }

    /**
     * 完整流水线：
     *   分析 → 解析脚本 →【先TTS配音测时长】→ 用实际时长剪视频 → 用实际时长做字幕 → 渲染
     */
    private void executeFullPipeline(ProcessTask task) {
        try {
            String workDir = uploadBasePath + "/output/" + task.getTaskId();
            Files.createDirectories(Paths.get(workDir));

            // ===== 阶段1：分析素材 (0-10%) =====
            updateProgress(task, 0, "analyzing", "正在分析视频素材...");
            List<String> validVideos = resolveVideoPaths(task.getInputFiles());
            if (validVideos.isEmpty()) { failTask(task, "没有可用的视频素材"); return; }
            List<Double> durations = new ArrayList<>();
            for (int i = 0; i < validVideos.size(); i++) {
                durations.add(getVideoDuration(validVideos.get(i)));
            }
            updateProgress(task, 8, "analyzing", "找到 " + validVideos.size() + " 个视频素材");

            // ===== 阶段2：解析脚本 (8-12%) =====
            List<ScriptSection> sections = parseScriptContent(task.getScriptContent());
            if (sections.isEmpty()) {
                sections = generateDefaultSections(task.getProductName(), durations);
            }
            updateProgress(task, 12, "analyzing", "脚本解析完成，共 " + sections.size() + " 个段落");

            // ===== 阶段3：【核心】先TTS配音并测量每段实际时长 (12-55%) =====
            List<Double> actualAudioDurations = new ArrayList<>();
            List<String> ttsSegmentFiles = new ArrayList<>();
            if (task.isAutoVoice()) {
                String providerName = task.getVoiceProvider() != null ? task.getVoiceProvider() : "Edge-TTS";
                updateProgress(task, 14, "tts", "正在用 " + providerName + " 生成配音...");

                // 优先使用配音管理配置的音色，回退到旧版 int voiceType 映射
                String voiceCode = task.getVoiceCode();
                if (voiceCode == null || voiceCode.isEmpty()) {
                    voiceCode = VOICE_MAP.getOrDefault(task.getVoiceType(), VOICE_MAP.get(1));
                }
                String rate = task.getVoiceRate() != null ? task.getVoiceRate() : "+0%";
                String volume = task.getVoiceVolume() != null ? task.getVoiceVolume() : "+0%";

                for (int i = 0; i < sections.size(); i++) {
                    ScriptSection sec = sections.get(i);
                    String segFile = workDir + "/tts_seg" + i + ".mp3";
                    String narration = sec.getNarration();
                    if (narration != null && !narration.trim().isEmpty()) {
                        if ("doubao".equals(task.getVoiceProvider())) {
                            generateDoubaoTts(narration, voiceCode, segFile);
                        } else if ("indextts".equals(task.getVoiceProvider())) {
                            generateIndexttsTts(narration, voiceCode, segFile);
                        } else {
                            generateSingleTts(narration, voiceCode, rate, volume, segFile);
                        }
                    } else {
                        generateSilence(2, segFile);
                    }
                    // 用 ffprobe 测量实际音频时长
                    double actualDur = getAudioDuration(segFile);
                    actualAudioDurations.add(actualDur);
                    ttsSegmentFiles.add(segFile);
                    updateProgress(task, 14 + (int)(33.0 * (i + 1) / sections.size()), "tts",
                            "配音 " + (i+1) + "/" + sections.size() + "：" + sec.getTitle()
                            + "（音频 " + String.format("%.1f", actualDur) + "秒）");
                }
                // 合并所有配音片段
                String voiceAudio = workDir + "/voice.mp3";
                if (ttsSegmentFiles.size() > 1) {
                    mergeAudioFiles(ttsSegmentFiles, voiceAudio);
                } else {
                    Files.move(Paths.get(ttsSegmentFiles.get(0)), Paths.get(voiceAudio), StandardCopyOption.REPLACE_EXISTING);
                }
                task.setVoiceAudio(voiceAudio);
                updateProgress(task, 55, "tts", "配音完成（总时长 " + String.format("%.1f", actualAudioDurations.stream().mapToDouble(Double::doubleValue).sum()) + "秒）");
            } else {
                // 不用配音时用脚本预估时长
                for (ScriptSection s : sections) {
                    actualAudioDurations.add(Math.max(2, s.getEndTime() - s.getStartTime()));
                }
                updateProgress(task, 55, "tts", "跳过配音");
            }

            // ==== 阶段4：用实际音频时长剪视频 (55-70%) =====
            updateProgress(task, 57, "editing", "正在按配音节奏剪辑视频...");
            List<String> clipFiles = smartClipByDurations(validVideos, durations, actualAudioDurations, sections, workDir, task);
            String mergedVideo = workDir + "/merged.mp4";
            if (clipFiles.size() == 1) {
                Files.copy(Paths.get(clipFiles.get(0)), Paths.get(mergedVideo), StandardCopyOption.REPLACE_EXISTING);
            } else {
                mergeVideos(clipFiles, mergedVideo, task);
            }
            updateProgress(task, 70, "editing", "视频剪辑完成");

            // ===== 阶段5：用实际音频时长做字幕 (70-85%) =====
            updateProgress(task, 72, "subtitle", "正在生成字幕...");
            String srtFile = workDir + "/subtitle.srt";
            generateSubtitleByDurations(task, srtFile, sections, actualAudioDurations);
            updateProgress(task, 85, "subtitle", "字幕生成完成");

            // ===== 阶段6：最终合成 (85-100%) =====
            updateProgress(task, 87, "rendering", "正在合成音画字幕...");
            String outputFile = uploadBasePath + "/video/edited_" + task.getTaskId() + ".mp4";
            Files.createDirectories(Paths.get(uploadBasePath + "/video"));
            renderFinal(mergedVideo, task.getVoiceAudio(), srtFile, outputFile, task);
            updateProgress(task, 100, "completed", "视频生成完成！");

            task.setStatus("completed");
            task.setProgress(100);
            task.setStage("completed");
            task.setOutputUrl("/uploads/video/edited_" + task.getTaskId() + ".mp4");
            task.setVoiceGenerated(task.isAutoVoice());
            task.setSubtitleGenerated(true);

            log.info("视频处理完成: taskId={}, output={}", task.getTaskId(), task.getOutputUrl());

        } catch (Exception e) {
            log.error("视频处理失败: taskId=" + task.getTaskId(), e);
            failTask(task, "处理失败: " + e.getMessage());
        }
    }

    // ========== 脚本解析 ==========

    private List<ScriptSection> parseScriptContent(String scriptContent) {
        List<ScriptSection> sections = new ArrayList<>();
        if (scriptContent == null || scriptContent.trim().isEmpty()) return sections;
        try {
            JsonNode root = objectMapper.readTree(scriptContent);
            JsonNode arr = root.get("sections");
            if (arr == null || !arr.isArray()) return sections;
            for (JsonNode s : arr) {
                ScriptSection sec = new ScriptSection();
                sec.setTitle(s.has("title") ? s.get("title").asText() : "");
                sec.setTime(s.has("time") ? s.get("time").asText() : "");
                sec.setContent(s.has("content") ? s.get("content").asText() : "");
                sec.setNarration(extractNarration(sec.getContent()));
                parseTimeRange(sec);
                sections.add(sec);
            }
        } catch (Exception e) { log.error("解析脚本失败", e); }
        return sections;
    }

    private String extractNarration(String content) {
        if (content == null || content.isEmpty()) return "";
        Matcher m = NARRATION_PATTERN.matcher(content);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(m.group(1).trim());
        }
        return sb.toString();
    }

    private void parseTimeRange(ScriptSection s) {
        String t = s.getTime();
        if (t == null || t.isEmpty() || !t.contains("-")) { s.setStartTime(0); s.setEndTime(30); return; }
        try {
            String[] p = t.split("-");
            s.setStartTime(parseTimeToSeconds(p[0].trim()));
            s.setEndTime(parseTimeToSeconds(p[1].trim()));
        } catch (Exception e) { s.setStartTime(0); s.setEndTime(30); }
    }

    private double parseTimeToSeconds(String time) {
        String[] p = time.split(":");
        if (p.length == 3) return Integer.parseInt(p[0]) * 3600 + Integer.parseInt(p[1]) * 60 + Integer.parseInt(p[2]);
        if (p.length == 2) return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
        return 0;
    }

    private List<ScriptSection> generateDefaultSections(String productName, List<Double> durations) {
        List<ScriptSection> sections = new ArrayList<>();
        String name = productName != null ? productName : "这款产品";
        if (durations.size() == 1) {
            double dur = durations.get(0);
            sections.add(new ScriptSection("开场白", "00:00-00:05", "", "大家好，今天为大家带来" + name + "的精彩测评。", 0, Math.min(5, dur)));
            sections.add(new ScriptSection("展示", "00:05-" + fmt(dur*0.5), "", "让我们深入了解" + name + "的实际表现。", 5, Math.min(dur*0.5, dur)));
            sections.add(new ScriptSection("总结", fmt(dur-5)+"-"+fmt(dur), "", "以上就是" + name + "的测评，感谢观看！", Math.max(dur-5, dur*0.5), dur));
        } else {
            double st = 0;
            for (int i = 0; i < durations.size(); i++) {
                double d = durations.get(i);
                String title = (i==0) ? "开场白" : (i==durations.size()-1) ? "总结" :
                        new String[]{"外观设计","性能表现","使用体验","续航能力","拍照效果","音质表现"}[i%6];
                String nr = (i==0) ? "大家好，今天为大家带来" + name + "的精彩测评。"
                        : (i==durations.size()-1) ? "以上就是" + name + "的测评，感谢观看！"
                        : "接下来看" + name + "在" + title + "方面的表现。";
                sections.add(new ScriptSection(title, fmt(st)+"-"+fmt(st+d), "", nr, st, st+d));
                st += d;
            }
        }
        return sections;
    }
    private String fmt(double s) { int m = (int)(s/60); return String.format("%02d:%02d", m, (int)(s%60)); }

    // ========== 智能剪辑（按实际音频时长） ==========

    private List<String> smartClipByDurations(List<String> videoPaths, List<Double> videoDurations,
                                              List<Double> clipDurations, List<ScriptSection> sections,
                                              String workDir, ProcessTask task) throws Exception {
        List<String> clipFiles = new ArrayList<>();
        double accumulated = 0;
        int vi = 0; // 当前视频索引

        for (int si = 0; si < clipDurations.size(); si++) {
            double needDuration = clipDurations.get(si);
            // 在新视频上均匀分配起始位置
            double clipStart = (videoDurations.get(vi) - needDuration) / 2;
            if (clipStart < 0) clipStart = 0;
            if (clipStart + needDuration > videoDurations.get(vi)) {
                needDuration = videoDurations.get(vi) - clipStart;
                if (needDuration < 1) needDuration = 1;
            }

            String clipFile = workDir + "/clip_" + String.format("%03d", si) + ".mp4";
            extractClip(videoPaths.get(vi), clipFile, clipStart, clipStart + needDuration, task);
            clipFiles.add(clipFile);

            updateProgress(task, 57 + (int)(13.0 * (si + 1) / clipDurations.size()), "editing",
                    "剪辑 " + (si+1) + "/" + clipDurations.size() + "：" + sections.get(si).getTitle());

            // 循环使用视频
            vi = (vi + 1) % videoPaths.size();
        }
        return clipFiles;
    }

    private void extractClip(String input, String output, double start, double end, ProcessTask task) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(
                FFMPEG_PATH, "-y", "-ss", String.valueOf(start), "-t", String.valueOf(end - start),
                "-i", input, "-c:v", "libx264", "-preset", "fast", "-crf", "23",
                "-c:a", "aac", "-b:a", "128k", "-r", String.valueOf(task.getOutputFps()),
                "-movflags", "+faststart", output
        ));
        execProcess(cmd, "截取片段");
    }

    // ========== 字幕生成（按实际音频时长） ==========

    private void generateSubtitleByDurations(ProcessTask task, String srtPath,
                                              List<ScriptSection> sections,
                                              List<Double> actualDurations) throws Exception {
        StringBuilder sb = new StringBuilder();
        int seq = 1;
        double timeOffset = 0;

        for (int i = 0; i < sections.size(); i++) {
            ScriptSection sec = sections.get(i);
            String nr = sec.getNarration();
            double sectionDur = actualDurations.get(i);

            if (nr == null || nr.trim().isEmpty()) {
                timeOffset += sectionDur;
                continue;
            }

            List<String> lines = splitNarrationToSubtitles(nr);
            double perLine = sectionDur / lines.size();

            for (String line : lines) {
                addSrtEntry(sb, seq++, timeOffset, timeOffset + perLine, line);
                timeOffset += perLine;
            }
        }
        Files.writeString(Paths.get(srtPath), sb.toString(), StandardCharsets.UTF_8);
    }

    private List<String> splitNarrationToSubtitles(String nr) {
        List<String> lines = new ArrayList<>();
        if (nr == null || nr.isEmpty()) return lines;
        String[] parts = nr.split("[，。！？；、]");
        for (String p : parts) {
            p = p.trim();
            if (p.isEmpty()) continue;
            if (p.length() <= 20) { lines.add(p); }
            else {
                for (int i = 0; i < p.length(); i += 18) {
                    lines.add(p.substring(i, Math.min(i + 18, p.length())));
                }
            }
        }
        if (lines.isEmpty()) lines.add(nr.substring(0, Math.min(nr.length(), 20)));
        return lines;
    }

    private void addSrtEntry(StringBuilder sb, int seq, double start, double end, String text) {
        sb.append(seq).append("\n");
        sb.append(formatSrtTime(start)).append(" --> ").append(formatSrtTime(end)).append("\n");
        sb.append(text).append("\n\n");
    }

    private String formatSrtTime(double seconds) {
        int h = (int) (seconds / 3600);
        int m = (int) ((seconds % 3600) / 60);
        int s = (int) (seconds % 60);
        int ms = (int) ((seconds % 1) * 1000);
        return String.format("%02d:%02d:%02d,%03d", h, m, s, ms);
    }

    // ========== Edge-TTS ==========

    private void generateSingleTts(String text, String voice, String rate, String volume, String out) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(EDGE_TTS_PATH, "--voice", voice, "--text", text, "--write-media", out));
        if (rate != null && !rate.isEmpty()) { cmd.add("--rate"); cmd.add(rate); }
        if (volume != null && !volume.isEmpty()) { cmd.add("--volume"); cmd.add(volume); }
        execProcess(cmd, "TTS");
    }

    private void generateSilence(int durSec, String out) throws Exception {
        execProcess(List.of(FFMPEG_PATH, "-y", "-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo",
                "-t", String.valueOf(durSec), "-c:a", "libmp3lame", out), "静音");
    }

    /** 使用豆包 TTS 生成配音 */
    private void generateDoubaoTts(String text, String voiceCode, String out) throws Exception {
        String appId = getDoubaoConfig("doubao.tts.appid");
        String token = getDoubaoConfig("doubao.tts.token");
        String cluster = getDoubaoConfig("doubao.tts.cluster");
        if (cluster.isEmpty()) cluster = "volcano_tts";
        if (appId.isEmpty() || token.isEmpty()) throw new RuntimeException("豆包 TTS 未配置");

        List<String> cmd = List.of(PYTHON_PATH, DOUBAO_TTS_SCRIPT, out, appId, token, cluster, voiceCode, text);
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String stdout = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int code = p.waitFor();
        if (code != 0) throw new RuntimeException("豆包 TTS 失败: " + stdout.trim());
    }

    private String getDoubaoConfig(String key) {
        SysConfig config = sysConfigMapper.selectOne(new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, key));
        return config != null && config.getConfigValue() != null ? config.getConfigValue() : "";
    }

    /** 使用 IndexTTS 生成配音 */
    private void generateIndexttsTts(String text, String voiceId, String out) throws Exception {
        // IndexTTS 输出 WAV，先写 .wav 再转 mp3
        String wavOut = out.replaceAll("\\.mp3$", ".wav");
        List<String> cmd = List.of(PYTHON_PATH, INDEXTTS_SCRIPT, "generate", wavOut, INDEXTTS_API, voiceId, text, "1.0");
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String stdout = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) throw new RuntimeException("IndexTTS 失败: " + stdout.trim());
        // WAV → MP3
        execProcess(List.of(FFMPEG_PATH, "-y", "-i", wavOut, "-c:a", "libmp3lame", "-b:a", "192k", out), "WAV→MP3");
        Files.deleteIfExists(Paths.get(wavOut));
    }

    private void mergeAudioFiles(List<String> files, String out) throws Exception {
        String concat = out + ".txt";
        StringBuilder sb = new StringBuilder();
        for (String f : files) sb.append("file '").append(f.replace("\\", "/")).append("'\n");
        Files.writeString(Paths.get(concat), sb.toString());
        execProcess(List.of(FFMPEG_PATH, "-y", "-f", "concat", "-safe", "0",
                "-i", concat, "-c:a", "libmp3lame", "-b:a", "192k", out), "合并音频");
        Files.deleteIfExists(Paths.get(concat));
    }

    // ========== FFmpeg 操作 ==========

    private void mergeVideos(List<String> paths, String out, ProcessTask task) throws Exception {
        String concat = out + ".txt";
        StringBuilder sb = new StringBuilder();
        for (String p : paths) sb.append("file '").append(p.replace("'", "'\\''")).append("'\n");
        Files.writeString(Paths.get(concat), sb.toString());
        execProcess(new ArrayList<>(List.of(
                FFMPEG_PATH, "-y", "-f", "concat", "-safe", "0", "-i", concat,
                "-c:v", "libx264", "-preset", "fast", "-crf", "23",
                "-c:a", "aac", "-b:a", "128k", "-r", String.valueOf(task.getOutputFps()),
                "-movflags", "+faststart", out
        )), "合并视频");
        Files.deleteIfExists(Paths.get(concat));
    }

    private void renderFinal(String video, String voice, String srt, String out, ProcessTask task) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add(FFMPEG_PATH); cmd.add("-y"); cmd.add("-i"); cmd.add(video);

        boolean hasVoice = voice != null && Files.exists(Paths.get(voice));
        if (hasVoice) { cmd.add("-i"); cmd.add(voice); }

        List<String> filters = new ArrayList<>();
        if (srt != null && Files.exists(Paths.get(srt))) {
            filters.add(buildSubtitleFilter(srt, task));
        }
        if (!filters.isEmpty()) {
            cmd.add("-vf");
            cmd.add(String.join(",", filters));
        }

        if (hasVoice) {
            cmd.add("-filter_complex");
            cmd.add("[0:a]volume=0.15[bg];[1:a]volume=1.0[fg];[bg][fg]amix=inputs=2:duration=longest[outa]");
            cmd.add("-map"); cmd.add("0:v");
            cmd.add("-map"); cmd.add("[outa]");
        }

        cmd.addAll(List.of("-c:v", "libx264", "-preset", "fast", "-crf", "23",
                "-c:a", "aac", "-b:a", "192k", "-pix_fmt", "yuv420p",
                "-shortest", "-movflags", "+faststart", out));
        execProcess(cmd, "最终渲染");
    }

    /** 将 #RRGGBB hex 转为 ASS &HBBGGRR 格式 */
    private static String hexToAss(String hex) {
        if (hex == null || hex.length() < 7) return "&H00FFFFFF";
        String r = hex.substring(1, 3);
        String g = hex.substring(3, 5);
        String b = hex.substring(5, 7);
        return "&H00" + b + g + r;
    }

    /** 字幕样式定义 */
    private record SubStyle(String color, String outline, String bgColor, String fontSize) {}
    private static final SubStyle[] SUB_STYLES = {
        new SubStyle("#FFFFFF", "#000000", "rgba(0,0,0,0.4)",   "22"),  // 0 简约白字
        new SubStyle("#00FFCC", "#003333", "transparent",        "24"),  // 1 科技青字
        new SubStyle("#FFD700", "#663300", "rgba(0,0,0,0.3)",   "26"),  // 2 卡通黄字
        new SubStyle("#FFFFFF", "#000000", "transparent",        "20"),  // 3 电影白字
        new SubStyle("#FF69B4", "#000000", "transparent",        "24"),  // 4 霓虹粉字
        new SubStyle("#FFFFFF", "#1a1a1a", "rgba(0,0,0,0.5)",   "20"),  // 5 新闻白字
        new SubStyle("#FFD700", "#553800", "transparent",        "24"),  // 6 复古金字
        new SubStyle("#00FF41", "#003300", "rgba(0,0,0,0.3)",   "22"),  // 7 深夜绿字
        new SubStyle("#FF9800", "#663300", "rgba(0,0,0,0.35)",  "24"),  // 8 暖橙字幕
        new SubStyle("#00BFFF", "#001a33", "transparent",        "22"),  // 9 冰蓝字幕
        new SubStyle("#FFFFFF", "#000000", "#000000",            "22"),  // 10 黑白硬朗
        new SubStyle("#FFFFFF", "#CC3366", "rgba(255,105,180,0.3)","24"), // 11 少女粉白
        new SubStyle("#FFFFFF", "none",    "transparent",        "20"),  // 12 极简透明
        new SubStyle("#FFFFFF", "#000000", "rgba(0,0,0,0.2)",   "26"),  // 13 手写草书
        new SubStyle("#FFFFFF", "#000000", "rgba(0,0,0,0.45)",  "28"),  // 14 抖音白字
        new SubStyle("#FF80AB", "#880E4F", "transparent",        "24"),  // 15 二次元粉
    };

    private String buildSubtitleFilter(String srt, ProcessTask task) {
        String escaped = srt.replace("\\", "/").replace(":", "\\:");
        int styleIdx = task.getSubtitleStyle();
        if (styleIdx < 0 || styleIdx >= SUB_STYLES.length) styleIdx = 0;
        SubStyle ss = SUB_STYLES[styleIdx];

        String fontFamily = task.getSubtitleFont() != null ? task.getSubtitleFont() : "Microsoft YaHei";
        String primaryColour = hexToAss(ss.color());
        String outlineColour = "none".equals(ss.outline()) ? "&H00000000" : hexToAss(ss.outline());
        String backColour = "transparent".equals(ss.bgColor()) ? "&H00000000"
                : ss.bgColor().startsWith("rgba") ? "&H66000000"
                : hexToAss(ss.bgColor());
        String fontSize = ss.fontSize();

        return String.format("subtitles='%s':force_style='FontName=%s,FontSize=%s,PrimaryColour=%s," +
                        "OutlineColour=%s,BackColour=%s,Outline=1,Shadow=1,MarginV=30,Alignment=2'",
                escaped, fontFamily, fontSize, primaryColour, outlineColour, backColour);
    }

    // ========== 工具 ==========

    private List<String> resolveVideoPaths(List<String> inputFiles) {
        List<String> valid = new ArrayList<>();
        for (String fp : inputFiles) {
            String cp = fp;
            if (cp.startsWith("/")) cp = cp.substring(1);
            if (cp.startsWith("uploads/")) cp = cp.substring("uploads/".length());
            String rp = uploadBasePath + "/" + cp;
            if (Files.exists(Paths.get(rp))) { valid.add(rp); log.info("找到视频: {}", rp); }
            else log.warn("视频不存在: {}", rp);
        }
        return valid;
    }

    private double getVideoDuration(String path) throws Exception {
        return getMediaDuration(path);
    }

    private double getAudioDuration(String path) throws Exception {
        return getMediaDuration(path);
    }

    private double getMediaDuration(String path) throws Exception {
        List<String> cmd = List.of(FFPROBE_PATH, "-v", "error", "-show_entries", "format=duration",
                "-of", "default=noprint_wrappers=1:nokey=1", path);
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes()).trim();
        p.waitFor();
        try { return Double.parseDouble(out); } catch (NumberFormatException e) { return 30.0; }
    }

    private void execProcess(List<String> cmd, String desc) throws Exception {
        log.info("执行[{}]: {}", desc, String.join(" ", cmd));
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
        String l;
        while ((l = r.readLine()) != null) log.debug("[{}] {}", desc, l);
        if (p.waitFor() != 0) throw new RuntimeException(desc + " 失败");
    }

    private void parseParams(ProcessTask task, Map<String, Object> request) {
        Object vf = request.get("video_files");
        if (vf instanceof List) task.setInputFiles((List<String>) vf);
        Object av = request.get("auto_voice");
        task.setAutoVoice(av instanceof Boolean ? (Boolean) av : true);
        Object vt = request.get("voice_type");
        task.setVoiceType(vt instanceof Integer ? (Integer) vt : 1);
        Object ss = request.get("subtitle_style");
        task.setSubtitleStyle(ss instanceof Integer ? (Integer) ss : 0);
        Object fps = request.get("output_fps");
        task.setOutputFps(fps instanceof Integer ? (Integer) fps : 30);
        Object pn = request.get("productName");
        if (pn != null) task.setProductName(pn.toString());
        Object sc = request.get("scriptContent");
        if (sc != null) {
            if (sc instanceof String) task.setScriptContent((String) sc);
            else try { task.setScriptContent(objectMapper.writeValueAsString(sc)); }
                 catch (Exception e) { log.warn("脚本序列化失败", e); }
        }
        // 配音字幕管理对接参数
        Object vp = request.get("voice_provider");
        if (vp != null) task.setVoiceProvider(vp.toString());
        Object vc = request.get("voice_code");
        if (vc != null) task.setVoiceCode(vc.toString());
        Object vr = request.get("voice_rate");
        if (vr != null) task.setVoiceRate(vr.toString());
        Object vvol = request.get("voice_volume");
        if (vvol != null) task.setVoiceVolume(vvol.toString());
        Object sf = request.get("subtitle_font");
        if (sf != null) task.setSubtitleFont(sf.toString());
    }

    private void updateProgress(ProcessTask t, int p, String stage, String msg) {
        t.setProgress(p); t.setStage(stage); t.setMessage(msg);
    }
    private void failTask(ProcessTask t, String msg) { t.setStatus("failed"); t.setMessage(msg); }
    private Map<String, Object> buildResult(ProcessTask t) {
        Map<String, Object> r = new HashMap<>();
        r.put("task_id", t.getTaskId()); r.put("status", t.getStatus()); r.put("progress", t.getProgress());
        r.put("message", t.getMessage()); r.put("stage", t.getStage());
        r.put("output_url", t.getOutputUrl() != null ? t.getOutputUrl() : "");
        r.put("has_voice", t.isVoiceGenerated()); r.put("has_subtitle", t.isSubtitleGenerated());
        return r;
    }
    private String getVoiceName(int t) { return switch(t) { case 0->"男声"; case 1->"女声"; case 2->"AI合成"; default->"女声"; }; }
    private String getSubtitleStyleName(int s) { return switch(s) { case 0->"简约"; case 1->"科技"; case 2->"卡通"; default->"简约"; }; }

    // ========== 数据模型 ==========

    @Data
    static class ProcessTask {
        String taskId, status, stage, message, outputUrl, productName, scriptContent, voiceAudio;
        List<String> inputFiles;
        boolean autoVoice, voiceGenerated, subtitleGenerated;
        int voiceType, subtitleStyle, outputFps, progress;
        // 配音字幕管理对接参数
        String voiceProvider, voiceCode, voiceRate, voiceVolume, subtitleFont;
    }

    @Data
    static class ScriptSection {
        String title, time, content, narration;
        double startTime, endTime;
        ScriptSection() {}
        ScriptSection(String title, String time, String content, String narration, double startTime, double endTime) {
            this.title=title; this.time=time; this.content=content; this.narration=narration;
            this.startTime=startTime; this.endTime=endTime;
        }
    }
}
