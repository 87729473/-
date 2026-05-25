package com.autoreview.controller;

import com.autoreview.common.Result;
import com.autoreview.dto.ProjectDTO;
import com.autoreview.entity.User;
import com.autoreview.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;

/**
 * 测评项目控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/project")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    /**
     * 创建项目
     */
    @PostMapping
    public Result<ProjectDTO.ProjectResponse> createProject(
            @Valid @RequestBody ProjectDTO.CreateRequest request,
            @AuthenticationPrincipal User user) {
        // 开发模式：如果用户未登录，使用默认用户ID
        Long userId = user != null ? user.getId() : 1L;
        log.info("创建项目: userId={}, name={}", userId, request.getName());
        ProjectDTO.ProjectResponse response = projectService.createProject(request, userId);
        return Result.success(response);
    }

    /**
     * 更新项目
     */
    @PutMapping("/{id}")
    public Result<ProjectDTO.ProjectResponse> updateProject(
            @PathVariable Long id,
            @RequestBody ProjectDTO.UpdateRequest request) {
        log.info("更新项目: id={}", id);
        ProjectDTO.ProjectResponse response = projectService.updateProject(id, request);
        return Result.success(response);
    }

    /**
     * 获取项目详情
     */
    @GetMapping("/{id}")
    public Result<ProjectDTO.ProjectResponse> getProjectDetail(@PathVariable Long id) {
        log.info("获取项目详情: id={}", id);
        ProjectDTO.ProjectResponse response = projectService.getProjectDetail(id);
        return Result.success(response);
    }

    /**
     * 分页查询项目列表
     */
    @GetMapping("/list")
    public Result<ProjectDTO.PageResponse> listProjects(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Integer productType,
            @RequestParam(required = false) Integer reviewType,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @AuthenticationPrincipal User user) {

        ProjectDTO.ListRequest request = new ProjectDTO.ListRequest();
        request.setKeyword(keyword);
        request.setStatus(status);
        request.setProductType(productType);
        request.setReviewType(reviewType);
        request.setPageNum(pageNum);
        request.setPageSize(pageSize);

        // 开发模式：如果用户未登录，使用默认用户ID
        Long userId = user != null ? user.getId() : 1L;
        ProjectDTO.PageResponse response = projectService.listProjects(request, userId);
        return Result.success(response);
    }

    /**
     * 删除项目
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteProject(@PathVariable Long id) {
        log.info("删除项目: id={}", id);
        projectService.deleteProject(id);
        return Result.success();
    }

    /**
     * 生成测评脚本
     */
    @PostMapping("/{id}/generate-script")
    public Result<Void> generateScript(
            @PathVariable Long id,
            @RequestBody(required = false) ProjectDTO.GenerateScriptRequest request) {
        log.info("生成脚本: projectId={}, modelType={}", id,
                request != null ? request.getModelType() : "cloud");
        String customPrompt = request != null ? request.getCustomPrompt() : null;
        String modelType = request != null && request.getModelType() != null ? request.getModelType() : "cloud";
        projectService.generateScript(id, customPrompt, modelType);
        return Result.success();
    }

    /**
     * 开始视频剪辑
     */
    @PostMapping("/{id}/start-edit")
    public Result<Void> startEditing(
            @PathVariable Long id,
            @RequestBody(required = false) ProjectDTO.StartEditRequest request) {
        log.info("开始剪辑: projectId={}", id);
        Boolean autoEdit = request != null ? request.getAutoEdit() : true;
        projectService.startEditing(id, autoEdit);
        return Result.success();
    }

    /**
     * 获取脚本生成进度
     */
    @GetMapping("/{id}/generate-progress")
    public Result<java.util.Map<String, Object>> getGenerateProgress(@PathVariable Long id) {
        log.info("获取脚本生成进度: projectId={}", id);
        java.util.Map<String, Object> progress = projectService.getGenerateProgress(id);
        return Result.success(progress);
    }

    /**
     * 获取本地大模型状态（NovaMax 服务）
     */
    @GetMapping("/local-llm/status")
    public Result<Map<String, Object>> getLocalLLMStatus() {
        Map<String, Object> status = new HashMap<>();
        String novaMaxUrl = "http://127.0.0.1:3001";

        try {
            // 查询 NovaMax 服务的模型列表
            URL url = new URL(novaMaxUrl + "/api/models");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                // 读取响应
                java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();

                // 解析模型列表
                com.alibaba.fastjson2.JSONObject json = com.alibaba.fastjson2.JSON.parseObject(response.toString());
                List<Map<String, Object>> allModels = new ArrayList<>();
                List<Map<String, Object>> runningModels = new ArrayList<>();

                // 兼容多种返回格式
                Object modelsObj = null;
                if (json != null) {
                    modelsObj = json.get("models");
                    if (modelsObj == null) {
                        modelsObj = json; // 可能直接返回数组
                    }
                }

                if (modelsObj instanceof List) {
                    for (Object item : (List<?>) modelsObj) {
                        Map<String, Object> modelInfo = new HashMap<>();
                        if (item instanceof Map) {
                            Map<?, ?> m = (Map<?, ?>) item;
                            modelInfo.put("id", m.get("id"));
                            modelInfo.put("name", m.get("name") != null ? m.get("name") : m.get("id"));
                            modelInfo.put("status", m.get("status"));
                            modelInfo.put("port", m.get("port"));
                        } else if (item instanceof com.alibaba.fastjson2.JSONObject) {
                            com.alibaba.fastjson2.JSONObject m = (com.alibaba.fastjson2.JSONObject) item;
                            modelInfo.put("id", m.getString("id"));
                            modelInfo.put("name", m.getString("name") != null ? m.getString("name") : m.getString("id"));
                            modelInfo.put("status", m.getString("status"));
                            modelInfo.put("port", m.getInteger("port"));
                        }
                        allModels.add(modelInfo);

                        if ("running".equals(modelInfo.get("status"))) {
                            runningModels.add(modelInfo);
                        }
                    }
                } else if (json != null && !json.containsKey("models")) {
                    // 可能是 { "model-id": { ... } } 格式
                    for (String key : json.keySet()) {
                        Map<String, Object> modelInfo = new HashMap<>();
                        com.alibaba.fastjson2.JSONObject m = json.getJSONObject(key);
                        if (m != null) {
                            modelInfo.put("id", key);
                            modelInfo.put("name", m.getString("name") != null ? m.getString("name") : key);
                            modelInfo.put("status", m.getString("status"));
                            modelInfo.put("port", m.getInteger("port"));
                            allModels.add(modelInfo);
                            if ("running".equals(modelInfo.get("status"))) {
                                runningModels.add(modelInfo);
                            }
                        }
                    }
                }

                status.put("connected", true);
                status.put("novamaxUrl", novaMaxUrl);
                status.put("allModels", allModels);
                status.put("runningModels", runningModels);
                status.put("runningCount", runningModels.size());
                status.put("totalCount", allModels.size());
                status.put("error", null);
            } else {
                status.put("connected", false);
                status.put("novamaxUrl", novaMaxUrl);
                status.put("allModels", new ArrayList<>());
                status.put("runningModels", new ArrayList<>());
                status.put("runningCount", 0);
                status.put("totalCount", 0);
                status.put("error", "NovaMax 服务返回错误: HTTP " + responseCode);
            }
            conn.disconnect();
        } catch (Exception e) {
            log.warn("连接 NovaMax 服务失败: {}", e.getMessage());
            status.put("connected", false);
            status.put("novamaxUrl", novaMaxUrl);
            status.put("allModels", new ArrayList<>());
            status.put("runningModels", new ArrayList<>());
            status.put("runningCount", 0);
            status.put("totalCount", 0);
            status.put("error", "无法连接到 NovaMax 服务: " + e.getMessage());
        }

        return Result.success(status);
    }

    /**
     * 获取所有状态枚举
     */
    @GetMapping("/status-options")
    public Result<java.util.List<java.util.Map<String, Object>>> getStatusOptions() {
        java.util.List<java.util.Map<String, Object>> options = new java.util.ArrayList<>();

        java.util.Map<String, Object> option0 = new java.util.HashMap<>();
        option0.put("value", 0);
        option0.put("label", "草稿");
        option0.put("color", "#909399");
        options.add(option0);

        java.util.Map<String, Object> option1 = new java.util.HashMap<>();
        option1.put("value", 1);
        option1.put("label", "生成脚本中");
        option1.put("color", "#409EFF");
        options.add(option1);

        java.util.Map<String, Object> option2 = new java.util.HashMap<>();
        option2.put("value", 2);
        option2.put("label", "脚本待审核");
        option2.put("color", "#E6A23C");
        options.add(option2);

        java.util.Map<String, Object> option3 = new java.util.HashMap<>();
        option3.put("value", 3);
        option3.put("label", "剪辑中");
        option3.put("color", "#409EFF");
        options.add(option3);

        java.util.Map<String, Object> option4 = new java.util.HashMap<>();
        option4.put("value", 4);
        option4.put("label", "渲染中");
        option4.put("color", "#409EFF");
        options.add(option4);

        java.util.Map<String, Object> option5 = new java.util.HashMap<>();
        option5.put("value", 5);
        option5.put("label", "已完成");
        option5.put("color", "#67C23A");
        options.add(option5);

        java.util.Map<String, Object> option6 = new java.util.HashMap<>();
        option6.put("value", 6);
        option6.put("label", "失败");
        option6.put("color", "#F56C6C");
        options.add(option6);

        return Result.success(options);
    }

    /**
     * 获取产品类型枚举
     */
    @GetMapping("/product-type-options")
    public Result<java.util.List<java.util.Map<String, Object>>> getProductTypeOptions() {
        java.util.List<java.util.Map<String, Object>> options = new java.util.ArrayList<>();

        java.util.Map<String, Object> option0 = new java.util.HashMap<>();
        option0.put("value", 0);
        option0.put("label", "软件");
        options.add(option0);

        java.util.Map<String, Object> option1 = new java.util.HashMap<>();
        option1.put("value", 1);
        option1.put("label", "硬件");
        options.add(option1);

        java.util.Map<String, Object> option2 = new java.util.HashMap<>();
        option2.put("value", 2);
        option2.put("label", "服务");
        options.add(option2);

        return Result.success(options);
    }

    /**
     * 获取测评类型枚举
     */
    @GetMapping("/review-type-options")
    public Result<java.util.List<java.util.Map<String, Object>>> getReviewTypeOptions() {
        java.util.List<java.util.Map<String, Object>> options = new java.util.ArrayList<>();

        java.util.Map<String, Object> option0 = new java.util.HashMap<>();
        option0.put("value", 0);
        option0.put("label", "开箱");
        options.add(option0);

        java.util.Map<String, Object> option1 = new java.util.HashMap<>();
        option1.put("value", 1);
        option1.put("label", "性能测试");
        options.add(option1);

        java.util.Map<String, Object> option2 = new java.util.HashMap<>();
        option2.put("value", 2);
        option2.put("label", "对比评测");
        options.add(option2);

        java.util.Map<String, Object> option3 = new java.util.HashMap<>();
        option3.put("value", 3);
        option3.put("label", "深度体验");
        options.add(option3);

        return Result.success(options);
    }
}
