package com.autoreview.service.impl;

import com.alibaba.fastjson2.JSON;
import com.autoreview.dto.ProjectDTO;
import com.autoreview.entity.MediaAsset;
import com.autoreview.entity.Project;
import com.autoreview.entity.SysConfig;
import com.autoreview.entity.User;
import com.autoreview.mapper.MediaAssetMapper;
import com.autoreview.mapper.ProjectMapper;
import com.autoreview.mapper.SysConfigMapper;
import com.autoreview.mapper.UserMapper;
import com.autoreview.service.LlmService;
import com.autoreview.service.ProjectService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * 测评项目服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectServiceImpl extends ServiceImpl<ProjectMapper, Project> implements ProjectService {

    private final ProjectMapper projectMapper;
    private final UserMapper userMapper;
    private final SysConfigMapper sysConfigMapper;
    private final MediaAssetMapper mediaAssetMapper;
    private final LlmService llmService;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    @Transactional
    public ProjectDTO.ProjectResponse createProject(ProjectDTO.CreateRequest request, Long creatorId) {
        Project project = new Project();
        project.setName(request.getName());
        project.setProductName(request.getProductName());
        project.setProductType(request.getProductType());
        project.setReviewType(request.getReviewType());
        project.setDescription(request.getDescription());
        project.setCreatorId(creatorId);
        project.setStatus(0); // 草稿状态

        if (request.getMaterialFiles() != null) {
            project.setMaterialFiles(JSON.toJSONString(request.getMaterialFiles()));
        }
        if (request.getConfigParams() != null) {
            project.setConfigParams(JSON.toJSONString(request.getConfigParams()));
        }

        projectMapper.insert(project);
        log.info("创建项目成功: id={}, name={}", project.getId(), project.getName());

        return convertToResponse(project);
    }

    @Override
    @Transactional
    public ProjectDTO.ProjectResponse updateProject(Long id, ProjectDTO.UpdateRequest request) {
        Project project = getById(id);
        if (project == null) {
            throw new RuntimeException("项目不存在");
        }

        if (StringUtils.hasText(request.getName())) {
            project.setName(request.getName());
        }
        if (StringUtils.hasText(request.getProductName())) {
            project.setProductName(request.getProductName());
        }
        if (request.getProductType() != null) {
            project.setProductType(request.getProductType());
        }
        if (request.getReviewType() != null) {
            project.setReviewType(request.getReviewType());
        }
        if (request.getDescription() != null) {
            project.setDescription(request.getDescription());
        }
        if (request.getMaterialFiles() != null) {
            project.setMaterialFiles(JSON.toJSONString(request.getMaterialFiles()));
        }
        if (request.getConfigParams() != null) {
            project.setConfigParams(JSON.toJSONString(request.getConfigParams()));
        }
        if (request.getOutputVideoPath() != null) {
            project.setOutputVideoPath(request.getOutputVideoPath());
        }
        if (request.getStatus() != null) {
            project.setStatus(request.getStatus());
        }

        projectMapper.updateById(project);
        log.info("更新项目成功: id={}", id);

        return convertToResponse(project);
    }

    @Override
    public ProjectDTO.ProjectResponse getProjectDetail(Long id) {
        Project project = getById(id);
        if (project == null) {
            throw new RuntimeException("项目不存在");
        }
        return convertToResponse(project);
    }

    @Override
    public ProjectDTO.PageResponse listProjects(ProjectDTO.ListRequest request, Long userId) {
        LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Project::getCreatorId, userId);

        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(w -> w.like(Project::getName, request.getKeyword())
                    .or()
                    .like(Project::getProductName, request.getKeyword()));
        }
        if (request.getStatus() != null) {
            wrapper.eq(Project::getStatus, request.getStatus());
        }
        if (request.getProductType() != null) {
            wrapper.eq(Project::getProductType, request.getProductType());
        }
        if (request.getReviewType() != null) {
            wrapper.eq(Project::getReviewType, request.getReviewType());
        }

        wrapper.orderByDesc(Project::getCreatedAt);

        Page<Project> page = new Page<>(request.getPageNum(), request.getPageSize());
        Page<Project> result = projectMapper.selectPage(page, wrapper);

        ProjectDTO.PageResponse response = new ProjectDTO.PageResponse();
        response.setList(result.getRecords().stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList()));
        response.setTotal(result.getTotal());
        response.setPageNum((int) result.getCurrent());
        response.setPageSize((int) result.getSize());

        return response;
    }

    @Override
    @Transactional
    public void deleteProject(Long id) {
        Project project = getById(id);
        if (project == null) {
            throw new RuntimeException("项目不存在");
        }
        projectMapper.deleteById(id);
        log.info("删除项目成功: id={}", id);
    }

    @Override
    @Transactional
    public void generateScript(Long projectId, String customPrompt, String modelType) {
        Project project = getById(projectId);
        if (project == null) {
            throw new RuntimeException("项目不存在");
        }

        // 更新状态为"生成脚本中"（允许覆盖重新生成）
        project.setStatus(1);
        projectMapper.updateById(project);

        // 异步执行脚本生成
        CompletableFuture.runAsync(() -> doGenerateScript(projectId, customPrompt, modelType));

        log.info("脚本生成任务已提交: projectId={}, modelType={}", projectId, modelType);
    }

    /**
     * 实际执行脚本生成（异步）
     */
    private void doGenerateScript(Long projectId, String customPrompt, String modelType) {
        try {
            // 重新获取项目（不在事务中）
            Project project = projectMapper.selectById(projectId);
            if (project == null) {
                log.error("项目不存在: projectId={}", projectId);
                return;
            }

            // 确定 LLM 配置
            String baseUrl;
            String apiKey;
            String model;
            int maxTokens = 4096;
            double temperature = 0.7;

            if ("local".equals(modelType)) {
                // 本地模型：从 NovaMax 服务获取运行中的模型
                baseUrl = getLocalModelBaseUrl();
                apiKey = "not-needed";
                model = getFirstRunningLocalModel();
                if (model == null) {
                    throw new RuntimeException("没有运行中的本地模型，请先在「本地大模型」页面启动模型");
                }
                log.info("使用本地模型生成脚本: baseUrl={}, model={}", baseUrl, model);
            } else {
                // 云端模型：从数据库配置获取
                baseUrl = getConfigValue("llm.base_url", "https://api.openai.com/v1");
                apiKey = getConfigValue("llm.api_key", "");
                model = getConfigValue("llm.model", "gpt-4");
                maxTokens = Integer.parseInt(getConfigValue("llm.max_tokens", "4096"));
                temperature = Double.parseDouble(getConfigValue("llm.temperature", "0.7"));

                if (!StringUtils.hasText(apiKey)) {
                    throw new RuntimeException("云端模型 API Key 未配置，请在设置页面配置");
                }
                log.info("使用云端模型生成脚本: baseUrl={}, model={}", baseUrl, model);
            }

            // 构建 prompt
            String systemPrompt = buildSystemPrompt(project);
            String userPrompt = buildUserPrompt(project, customPrompt);

            // 调用 LLM
            List<Map<String, String>> messages = List.of(
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user", "content", userPrompt)
            );

            String scriptContentRaw = llmService.chat(baseUrl, apiKey, model, messages, maxTokens, temperature);

            // 提取 JSON 内容（LLM 可能返回 markdown 代码块）
            String scriptContent = extractJsonFromMarkdown(scriptContentRaw);

            // 验证 JSON 格式
            try {
                JSON.parseObject(scriptContent);
            } catch (Exception e) {
                log.warn("LLM 返回的不是有效 JSON，尝试包装: {}", scriptContentRaw.substring(0, Math.min(200, scriptContentRaw.length())));
                // 如果不是 JSON，包装成前端期望的格式
                scriptContent = wrapPlainTextToJson(scriptContentRaw, customPrompt);
            }

            // 保存生成的脚本
            project.setScriptContent(scriptContent);
            project.setStatus(2); // 脚本待审核
            projectMapper.updateById(project);

            log.info("脚本生成成功: projectId={}", projectId);

        } catch (Exception e) {
            log.error("脚本生成失败: projectId={}, error={}", projectId, e.getMessage());
            // 更新状态为失败
            Project failedProject = projectMapper.selectById(projectId);
            if (failedProject != null) {
                failedProject.setStatus(6); // 失败
                projectMapper.updateById(failedProject);
            }
        }
    }

    /**
     * 获取本地模型的 Base URL（从 NovaMax 获取第一个运行中模型的端口）
     */
    private String getLocalModelBaseUrl() {
        try {
            java.net.URL url = new java.net.URL("http://127.0.0.1:3001/api/models");
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(3000);

            if (conn.getResponseCode() == 200) {
                java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();
                conn.disconnect();

                com.alibaba.fastjson2.JSONObject json = JSON.parseObject(response.toString());
                Object modelsObj = json != null ? json.get("models") : null;
                if (modelsObj instanceof List) {
                    for (Object item : (List<?>) modelsObj) {
                        if (item instanceof Map) {
                            Map<?, ?> m = (Map<?, ?>) item;
                            if ("running".equals(m.get("status")) && m.get("port") != null) {
                                return "http://127.0.0.1:" + m.get("port") + "/v1";
                            }
                        } else if (item instanceof com.alibaba.fastjson2.JSONObject) {
                            com.alibaba.fastjson2.JSONObject m = (com.alibaba.fastjson2.JSONObject) item;
                            if ("running".equals(m.getString("status")) && m.getInteger("port") != null) {
                                return "http://127.0.0.1:" + m.getInteger("port") + "/v1";
                            }
                        }
                    }
                }
            }
            conn.disconnect();
        } catch (Exception e) {
            log.warn("获取本地模型信息失败: {}", e.getMessage());
        }
        return "http://127.0.0.1:1234/v1"; // 默认端口
    }

    /**
     * 获取第一个运行中的本地模型名称
     */
    private String getFirstRunningLocalModel() {
        try {
            java.net.URL url = new java.net.URL("http://127.0.0.1:3001/api/models");
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(3000);

            if (conn.getResponseCode() == 200) {
                java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();
                conn.disconnect();

                com.alibaba.fastjson2.JSONObject json = JSON.parseObject(response.toString());
                Object modelsObj = json != null ? json.get("models") : null;
                if (modelsObj instanceof List) {
                    for (Object item : (List<?>) modelsObj) {
                        if (item instanceof Map) {
                            Map<?, ?> m = (Map<?, ?>) item;
                            if ("running".equals(m.get("status"))) {
                                return (String) m.get("id");
                            }
                        } else if (item instanceof com.alibaba.fastjson2.JSONObject) {
                            com.alibaba.fastjson2.JSONObject m = (com.alibaba.fastjson2.JSONObject) item;
                            if ("running".equals(m.getString("status"))) {
                                return m.getString("id");
                            }
                        }
                    }
                }
            }
            conn.disconnect();
        } catch (Exception e) {
            log.warn("获取本地模型列表失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 构建系统提示词
     */
    private String buildSystemPrompt(Project project) {
        return """
                你是一位专业的视频测评脚本撰写专家。你的任务是根据产品信息和测评类型，撰写一份完整、专业、吸引人的测评视频脚本。
                
                脚本要求：
                1. 结构清晰，包含：开场白、产品介绍、核心功能展示、使用体验、优缺点分析、总结推荐
                2. 语言生动有趣，适合视频口播
                3. 包含画面描述和旁白台词
                4. 控制在合理的视频时长内
                
                请以 JSON 格式输出脚本，格式如下：
                {
                  "customPrompt": "用户自定义提示词（如果有）",
                  "sections": [
                    {
                      "time": "00:00-00:15",
                      "title": "开场白",
                      "content": "旁白台词内容..."
                    },
                    {
                      "time": "00:15-01:00",
                      "title": "产品介绍",
                      "content": "旁白台词内容..."
                    }
                  ],
                  "references": [
                    {
                      "platform": "bilibili",
                      "title": "参考标题",
                      "url": "https://..."
                    }
                  ]
                }
                
                注意：
                - sections 是必填字段，每个段落必须包含 time（时间段）、title（标题）、content（旁白内容）
                - references 是可选字段，如果有联网搜索可以参考来源
                - 只返回 JSON，不要返回其他说明文字
                """;
    }

    /**
     * 从 markdown 代码块中提取 JSON
     */
    private String extractJsonFromMarkdown(String text) {
        if (text == null) {
            return "{}";
        }
        // 尝试提取 ```json ... ``` 或 ``` ... ``` 中的内容
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)\\s*```");
        java.util.regex.Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        // 如果没有代码块，尝试找到第一个 { 和最后一个 }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start != -1 && end != -1 && start < end) {
            return text.substring(start, end + 1);
        }
        return text.trim();
    }

    /**
     * 将纯文本包装成前端期望的 JSON 格式
     */
    private String wrapPlainTextToJson(String text, String customPrompt) {
        com.alibaba.fastjson2.JSONObject json = new com.alibaba.fastjson2.JSONObject();
        if (StringUtils.hasText(customPrompt)) {
            json.put("customPrompt", customPrompt);
        }

        // 将文本按段落分割
        String[] paragraphs = text.split("\\n\\n+");
        com.alibaba.fastjson2.JSONArray sections = new com.alibaba.fastjson2.JSONArray();

        int minute = 0;
        int second = 0;
        for (int i = 0; i < paragraphs.length; i++) {
            String para = paragraphs[i].trim();
            if (para.isEmpty()) continue;

            com.alibaba.fastjson2.JSONObject section = new com.alibaba.fastjson2.JSONObject();
            int startSec = minute * 60 + second;
            int endSec = startSec + 30; // 每段默认30秒
            section.put("time", String.format("%02d:%02d-%02d:%02d", minute, second, endSec / 60, endSec % 60));
            section.put("title", "段落 " + (i + 1));
            section.put("content", para);
            sections.add(section);

            second += 30;
            if (second >= 60) {
                minute++;
                second -= 60;
            }
        }

        json.put("sections", sections);
        return json.toJSONString();
    }

    /**
     * 构建用户提示词
     */
    private String buildUserPrompt(Project project, String customPrompt) {
        StringBuilder sb = new StringBuilder();
        sb.append("请为以下测评项目生成脚本：\n\n");
        sb.append("产品名称：").append(project.getProductName()).append("\n");
        sb.append("产品类型：").append(getProductTypeName(project.getProductType())).append("\n");
        sb.append("测评类型：").append(getReviewTypeName(project.getReviewType())).append("\n");
        if (StringUtils.hasText(project.getDescription())) {
            sb.append("项目描述：").append(project.getDescription()).append("\n");
        }
        if (StringUtils.hasText(customPrompt)) {
            sb.append("\n额外要求：").append(customPrompt).append("\n");
        }
        return sb.toString();
    }

    /**
     * 从数据库获取配置值
     */
    private String getConfigValue(String key, String defaultValue) {
        SysConfig config = sysConfigMapper.selectOne(
                new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, key)
        );
        return config != null ? config.getConfigValue() : defaultValue;
    }

    @Override
    @Transactional
    public void startEditing(Long projectId, Boolean autoEdit) {
        Project project = getById(projectId);
        if (project == null) {
            throw new RuntimeException("项目不存在");
        }

        if (project.getStatus() < 2) {
            throw new RuntimeException("请先生成并审核脚本");
        }

        // 更新状态为"剪辑中"
        project.setStatus(3);
        projectMapper.updateById(project);

        log.info("开始视频剪辑: projectId={}, autoEdit={}", projectId, autoEdit);

        // TODO: 调用剪辑服务
    }

    @Override
    public java.util.Map<String, Object> getGenerateProgress(Long projectId) {
        Project project = getById(projectId);
        if (project == null) {
            throw new RuntimeException("项目不存在");
        }

        java.util.Map<String, Object> progress = new java.util.HashMap<>();
        
        // 根据项目状态返回进度信息
        Integer status = project.getStatus();
        
        if (status == 1) {
            // 生成脚本中
            progress.put("phase", "generating");
            progress.put("percent", 50);
            progress.put("message", "正在生成测评脚本...");
            progress.put("detail", "AI正在分析素材并生成脚本内容");
        } else if (status == 2) {
            // 脚本待审核 - 生成完成
            progress.put("phase", "completed");
            progress.put("percent", 100);
            progress.put("message", "脚本生成完成");
            progress.put("detail", "脚本已生成完成，等待审核");
        } else if (status == 6) {
            // 失败
            progress.put("phase", "failed");
            progress.put("percent", 0);
            progress.put("message", "脚本生成失败");
            progress.put("detail", "请检查素材后重试");
        } else {
            // 其他状态
            progress.put("phase", "idle");
            progress.put("percent", 0);
            progress.put("message", "");
            progress.put("detail", "");
        }
        
        return progress;
    }

    @Override
    public String getStatusName(Integer status) {
        return switch (status) {
            case 0 -> "草稿";
            case 1 -> "生成脚本中";
            case 2 -> "脚本待审核";
            case 3 -> "剪辑中";
            case 4 -> "渲染中";
            case 5 -> "已完成";
            case 6 -> "失败";
            default -> "未知";
        };
    }

    @Override
    public String getProductTypeName(Integer type) {
        return switch (type) {
            case 0 -> "软件";
            case 1 -> "硬件";
            case 2 -> "服务";
            default -> "其他";
        };
    }

    @Override
    public String getReviewTypeName(Integer type) {
        return switch (type) {
            case 0 -> "开箱";
            case 1 -> "性能测试";
            case 2 -> "对比评测";
            case 3 -> "深度体验";
            default -> "其他";
        };
    }

    private ProjectDTO.ProjectResponse convertToResponse(Project project) {
        ProjectDTO.ProjectResponse response = new ProjectDTO.ProjectResponse();
        response.setId(project.getId());
        response.setName(project.getName());
        response.setProductName(project.getProductName());
        response.setProductType(project.getProductType());
        response.setProductTypeName(getProductTypeName(project.getProductType()));
        response.setReviewType(project.getReviewType());
        response.setReviewTypeName(getReviewTypeName(project.getReviewType()));
        response.setDescription(project.getDescription());
        response.setStatus(project.getStatus());
        response.setStatusName(getStatusName(project.getStatus()));
        response.setCreatorId(project.getCreatorId());

        // 获取创建者名称
        User creator = userMapper.selectById(project.getCreatorId());
        if (creator != null) {
            response.setCreatorName(creator.getNickname() != null ? creator.getNickname() : creator.getUsername());
        }

        // 解析JSON字段
        if (StringUtils.hasText(project.getMaterialFiles())) {
            List<String> filePaths = JSON.parseArray(project.getMaterialFiles(), String.class);
            response.setMaterialFiles(filePaths);

            // 查询素材详细信息
            List<Map<String, Object>> materialDetails = new ArrayList<>();
            for (String filePath : filePaths) {
                Map<String, Object> detail = new HashMap<>();
                detail.put("filePath", filePath);
                // 从文件路径提取文件名
                String fileName = filePath;
                if (filePath != null && filePath.contains("/")) {
                    fileName = filePath.substring(filePath.lastIndexOf("/") + 1);
                }
                detail.put("fileName", fileName);

                // 尝试从素材管理表查找完整信息
                try {
                    // 统一路径格式：确保有前导 /
                    String normalizedPath = filePath;
                    if (normalizedPath != null && !normalizedPath.startsWith("/")) {
                        normalizedPath = "/" + normalizedPath;
                    }

                    LambdaQueryWrapper<MediaAsset> query = new LambdaQueryWrapper<>();
                    query.eq(MediaAsset::getFilePath, normalizedPath)
                         .or().eq(MediaAsset::getFilePath, filePath)
                         .or().eq(MediaAsset::getFileName, fileName)
                         .eq(MediaAsset::getDeleted, 0)
                         .last("LIMIT 1");
                    MediaAsset asset = mediaAssetMapper.selectOne(query);
                    if (asset != null) {
                        detail.put("id", asset.getId());
                        detail.put("fileName", asset.getFileName());
                        detail.put("filePath", asset.getFilePath());
                        detail.put("type", asset.getType());
                        detail.put("fileSize", asset.getFileSize());
                        detail.put("thumbnail", asset.getThumbnail());
                        detail.put("duration", asset.getDuration());
                        detail.put("resolution", asset.getResolution());
                        detail.put("width", asset.getWidth());
                        detail.put("height", asset.getHeight());
                        detail.put("mimeType", asset.getMimeType());
                    }
                } catch (Exception e) {
                    log.warn("查询素材详情失败: filePath={}, error={}", filePath, e.getMessage());
                }
                materialDetails.add(detail);
            }
            response.setMaterialDetails(materialDetails);
        }
        if (StringUtils.hasText(project.getScriptContent())) {
            response.setScriptContent(JSON.parse(project.getScriptContent()));
        }
        if (StringUtils.hasText(project.getStoryboardData())) {
            response.setStoryboardData(JSON.parse(project.getStoryboardData()));
        }
        if (StringUtils.hasText(project.getConfigParams())) {
            response.setConfigParams(JSON.parseObject(project.getConfigParams(), ProjectDTO.ConfigParams.class));
        }

        response.setOutputVideoPath(project.getOutputVideoPath());
        // 拼接输出视频完整URL
        if (StringUtils.hasText(project.getOutputVideoPath())) {
            String path = project.getOutputVideoPath();
            if (!path.startsWith("/")) {
                path = "/" + path;
            }
            response.setOutputVideoUrl("http://localhost:8081" + path);
        }

        if (project.getCreatedAt() != null) {
            response.setCreatedAt(project.getCreatedAt().format(DATE_FORMATTER));
        }
        if (project.getUpdatedAt() != null) {
            response.setUpdatedAt(project.getUpdatedAt().format(DATE_FORMATTER));
        }

        return response;
    }
}
