package com.autoreview.controller;

import com.autoreview.common.Result;
import com.autoreview.entity.LlmConfigHistory;
import com.autoreview.entity.SysConfig;
import com.autoreview.entity.User;
import com.autoreview.mapper.LlmConfigHistoryMapper;
import com.autoreview.mapper.SysConfigMapper;
import com.autoreview.service.LlmService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 系统配置控制器
 */
@RestController
@RequestMapping("/api/config")
public class ConfigController {

    @Autowired
    private SysConfigMapper sysConfigMapper;

    @Autowired
    private LlmConfigHistoryMapper llmConfigHistoryMapper;

    @Autowired
    private LlmService llmService;

    // ==================== 配置管理API ====================

    /**
     * 获取配置列表（分页）
     */
    @GetMapping("/list")
    public Result<Map<String, Object>> getConfigList(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String keyword) {

        LambdaQueryWrapper<SysConfig> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.like(SysConfig::getConfigKey, keyword)
                    .or()
                    .like(SysConfig::getConfigValue, keyword);
        }
        wrapper.orderByAsc(SysConfig::getId);

        long total = sysConfigMapper.selectCount(wrapper);

        List<SysConfig> configs = sysConfigMapper.selectList(wrapper
                .last("LIMIT " + (pageNum - 1) * pageSize + ", " + pageSize));

        List<Map<String, Object>> list = new ArrayList<>();
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (SysConfig config : configs) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", config.getId());
            item.put("configKey", config.getConfigKey());
            item.put("configValue", config.getConfigValue());
            item.put("description", config.getDescription() != null ? config.getDescription() : "");
            item.put("createdAt", config.getCreatedAt() != null ? config.getCreatedAt().format(dtf) : "");
            item.put("updatedAt", config.getUpdatedAt() != null ? config.getUpdatedAt().format(dtf) : "");
            list.add(item);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", total);
        return Result.success(result);
    }

    /**
     * 新增配置
     */
    @PostMapping("/add")
    public Result<Void> addConfig(@RequestBody Map<String, String> data) {
        String key = data.get("configKey");
        String value = data.get("configValue");
        if (key == null || key.isEmpty()) {
            return Result.error("配置键不能为空");
        }
        // 检查是否已存在
        SysConfig existing = sysConfigMapper.selectOne(
                new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, key));
        if (existing != null) {
            return Result.error("配置键已存在");
        }
        SysConfig config = new SysConfig();
        config.setConfigKey(key);
        config.setConfigValue(value != null ? value : "");
        config.setDescription(data.get("description"));
        sysConfigMapper.insert(config);
        return Result.success();
    }

    /**
     * 编辑配置
     */
    @PutMapping("/update")
    public Result<Void> updateConfig(@RequestBody Map<String, Object> data) {
        Long id = Long.valueOf(data.get("id").toString());
        SysConfig config = sysConfigMapper.selectById(id);
        if (config == null) {
            return Result.error("配置不存在");
        }
        if (data.containsKey("configKey")) {
            config.setConfigKey((String) data.get("configKey"));
        }
        if (data.containsKey("configValue")) {
            config.setConfigValue((String) data.get("configValue"));
        }
        if (data.containsKey("description")) {
            config.setDescription((String) data.get("description"));
        }
        config.setUpdatedAt(LocalDateTime.now());
        sysConfigMapper.updateById(config);
        return Result.success();
    }

    /**
     * 按key更新或创建配置（upsert）
     */
    @PutMapping("/upsert")
    public Result<Void> upsertConfig(@RequestBody Map<String, String> data) {
        String key = data.get("configKey");
        String value = data.get("configValue");
        if (key == null || key.isEmpty()) {
            return Result.error("配置键不能为空");
        }
        setConfigValue(key, value != null ? value : "");
        return Result.success();
    }

    /**
     * 删除配置
     */
    @DeleteMapping("/delete/{id}")
    public Result<Void> deleteConfig(@PathVariable Long id) {
        sysConfigMapper.deleteById(id);
        return Result.success();
    }

    // ==================== 原有配置API ====================

    /**
     * 获取所有配置
     */
    @GetMapping
    public Result<Map<String, Object>> getConfig() {
        Map<String, Object> result = new HashMap<>();

        // LLM 配置
        Map<String, Object> llm = new HashMap<>();
        llm.put("LLM_API_KEY", getConfigValue("llm.api_key", ""));
        llm.put("LLM_MODEL", getConfigValue("llm.model", "gpt-4"));
        llm.put("LLM_BASE_URL", getConfigValue("llm.base_url", "https://api.openai.com/v1"));
        llm.put("LLM_MAX_TOKENS", Integer.parseInt(getConfigValue("llm.max_tokens", "4096")));
        llm.put("LLM_TEMPERATURE", Double.parseDouble(getConfigValue("llm.temperature", "0.7")));
        result.put("llm", llm);

        // RabbitMQ 配置
        Map<String, Object> rabbitmq = new HashMap<>();
        rabbitmq.put("RABBITMQ_HOST", getConfigValue("rabbitmq.host", "localhost"));
        rabbitmq.put("RABBITMQ_PORT", Integer.parseInt(getConfigValue("rabbitmq.port", "5672")));
        rabbitmq.put("RABBITMQ_USER", getConfigValue("rabbitmq.user", "guest"));
        rabbitmq.put("RABBITMQ_PASS", "");
        rabbitmq.put("RABBITMQ_QUEUE", getConfigValue("rabbitmq.queue", "autoreview"));
        result.put("rabbitmq", rabbitmq);

        // 回调配置
        Map<String, Object> callback = new HashMap<>();
        callback.put("JAVA_BACKEND_URL", getConfigValue("java.backend_url", "http://localhost:8081"));
        callback.put("CALLBACK_TIMEOUT", Integer.parseInt(getConfigValue("callback.timeout", "300000")) / 1000);
        result.put("callback", callback);

        // 服务信息
        Map<String, Object> server = new HashMap<>();
        server.put("API_HOST", "0.0.0.0");
        server.put("API_PORT", 8081);
        server.put("LOG_LEVEL", "INFO");
        result.put("server", server);

        return Result.success(result);
    }

    /**
     * 更新 LLM 配置
     */
    @PutMapping("/llm")
    public Result<Void> updateLLMConfig(@RequestBody Map<String, Object> data) {
        setConfigValue("llm.api_key", (String) data.get("LLM_API_KEY"));
        setConfigValue("llm.model", (String) data.get("LLM_MODEL"));
        setConfigValue("llm.base_url", (String) data.get("LLM_BASE_URL"));
        setConfigValue("llm.max_tokens", String.valueOf(data.get("LLM_MAX_TOKENS")));
        setConfigValue("llm.temperature", String.valueOf(data.get("LLM_TEMPERATURE")));
        return Result.success();
    }

    /**
     * 更新 RabbitMQ 配置
     */
    @PutMapping("/rabbitmq")
    public Result<Void> updateRabbitMQConfig(@RequestBody Map<String, Object> data) {
        setConfigValue("rabbitmq.host", (String) data.get("RABBITMQ_HOST"));
        setConfigValue("rabbitmq.port", String.valueOf(data.get("RABBITMQ_PORT")));
        setConfigValue("rabbitmq.user", (String) data.get("RABBITMQ_USER"));
        if (data.get("RABBITMQ_PASS") != null && !((String) data.get("RABBITMQ_PASS")).isEmpty()) {
            setConfigValue("rabbitmq.pass", (String) data.get("RABBITMQ_PASS"));
        }
        setConfigValue("rabbitmq.queue", (String) data.get("RABBITMQ_QUEUE"));
        return Result.success();
    }

    /**
     * 更新回调配置
     */
    @PutMapping("/callback")
    public Result<Void> updateCallbackConfig(@RequestBody Map<String, Object> data) {
        setConfigValue("java.backend_url", (String) data.get("JAVA_BACKEND_URL"));
        setConfigValue("callback.timeout", String.valueOf((Integer) data.get("CALLBACK_TIMEOUT") * 1000));
        return Result.success();
    }

    /**
     * 测试 LLM 连接（真正调用 LLM API 验证）
     */
    @PostMapping("/test-llm")
    public Result<Map<String, Object>> testLLMConnection(@RequestBody(required = false) Map<String, Object> data) {
        // 优先使用前端传递的配置，否则使用数据库配置
        String apiKey;
        String baseUrl;
        String model;

        if (data != null && data.get("apiKey") != null) {
            apiKey = (String) data.get("apiKey");
            baseUrl = (String) data.getOrDefault("baseUrl", "https://api.openai.com/v1");
            model = (String) data.getOrDefault("model", "gpt-4");
        } else {
            apiKey = getConfigValue("llm.api_key", "");
            baseUrl = getConfigValue("llm.base_url", "https://api.openai.com/v1");
            model = getConfigValue("llm.model", "gpt-4");
        }

        // 本地模型不需要 API Key
        if (apiKey == null || apiKey.isEmpty()) {
            if (baseUrl.contains("127.0.0.1") || baseUrl.contains("localhost")) {
                apiKey = "not-needed";
            } else {
                Map<String, Object> result = new HashMap<>();
                result.put("success", false);
                result.put("message", "API Key 未配置");
                return Result.success(result);
            }
        }

        // 真正调用 LLM API 测试连接
        Map<String, Object> result = llmService.testConnection(baseUrl, apiKey, model);
        return Result.success(result);
    }

    /**
     * 获取配置值
     */
    private String getConfigValue(String key, String defaultValue) {
        SysConfig config = sysConfigMapper.selectOne(
                new LambdaQueryWrapper<SysConfig>()
                        .eq(SysConfig::getConfigKey, key)
        );
        return config != null ? config.getConfigValue() : defaultValue;
    }

    /**
     * 设置配置值
     */
    private void setConfigValue(String key, String value) {
        SysConfig config = sysConfigMapper.selectOne(
                new LambdaQueryWrapper<SysConfig>()
                        .eq(SysConfig::getConfigKey, key)
        );
        if (config != null) {
            config.setConfigValue(value);
            sysConfigMapper.updateById(config);
        } else {
            config = new SysConfig();
            config.setConfigKey(key);
            config.setConfigValue(value);
            sysConfigMapper.insert(config);
        }
    }

    // ==================== LLM配置历史记录API ====================

    /**
     * 获取当前用户的LLM配置历史记录
     */
    @GetMapping("/llm/history")
    public Result<List<Map<String, Object>>> getLlmHistory(@AuthenticationPrincipal User user) {
        Long userId = user != null ? user.getId() : 1L;
        
        List<LlmConfigHistory> histories = llmConfigHistoryMapper.selectList(
                new LambdaQueryWrapper<LlmConfigHistory>()
                        .eq(LlmConfigHistory::getUserId, userId)
                        .orderByDesc(LlmConfigHistory::getCreatedAt)
                        .last("LIMIT 20")
        );
        
        List<Map<String, Object>> result = new ArrayList<>();
        for (LlmConfigHistory history : histories) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", history.getId());
            item.put("model", history.getModel());
            item.put("baseUrl", history.getBaseUrl());
            item.put("apiKey", history.getApiKey());
            item.put("maxTokens", history.getMaxTokens());
            item.put("temperature", history.getTemperature());
            item.put("isDefault", history.getIsDefault());
            item.put("time", history.getCreatedAt().toString());
            result.add(item);
        }
        
        return Result.success(result);
    }

    /**
     * 保存LLM配置到历史记录
     */
    @PostMapping("/llm/history")
    public Result<Void> saveLlmHistory(@RequestBody Map<String, Object> data, @AuthenticationPrincipal User user) {
        Long userId = user != null ? user.getId() : 1L;
        
        // 检查是否已存在相同配置
        String model = (String) data.get("model");
        String baseUrl = (String) data.get("baseUrl");
        
        LlmConfigHistory existing = llmConfigHistoryMapper.selectOne(
                new LambdaQueryWrapper<LlmConfigHistory>()
                        .eq(LlmConfigHistory::getUserId, userId)
                        .eq(LlmConfigHistory::getModel, model)
                        .eq(LlmConfigHistory::getBaseUrl, baseUrl)
        );
        
        if (existing != null) {
            // 更新现有记录
            existing.setApiKey((String) data.get("apiKey"));
            existing.setMaxTokens((Integer) data.get("maxTokens"));
            existing.setTemperature((Double) data.get("temperature"));
            existing.setUpdatedAt(LocalDateTime.now());
            llmConfigHistoryMapper.updateById(existing);
        } else {
            // 创建新记录
            LlmConfigHistory history = new LlmConfigHistory();
            history.setUserId(userId);
            history.setModel(model);
            history.setBaseUrl(baseUrl);
            history.setApiKey((String) data.get("apiKey"));
            history.setMaxTokens((Integer) data.getOrDefault("maxTokens", 4096));
            history.setTemperature((Double) data.getOrDefault("temperature", 0.7));
            history.setIsDefault(0);
            llmConfigHistoryMapper.insert(history);
        }
        
        return Result.success();
    }

    /**
     * 删除单条历史记录
     */
    @DeleteMapping("/llm/history/{id}")
    public Result<Void> deleteLlmHistory(@PathVariable Long id) {
        llmConfigHistoryMapper.deleteById(id);
        return Result.success();
    }

    /**
     * 清空当前用户的所有历史记录
     */
    @DeleteMapping("/llm/history")
    public Result<Void> clearLlmHistory(@AuthenticationPrincipal User user) {
        Long userId = user != null ? user.getId() : 1L;
        
        llmConfigHistoryMapper.delete(
                new LambdaQueryWrapper<LlmConfigHistory>()
                        .eq(LlmConfigHistory::getUserId, userId)
        );
        
        return Result.success();
    }

    /**
     * 设置默认配置
     */
    @PutMapping("/llm/history/{id}/default")
    public Result<Void> setDefaultLlmHistory(@PathVariable Long id, @AuthenticationPrincipal User user) {
        Long userId = user != null ? user.getId() : 1L;
        
        // 清除该用户的所有默认标记
        List<LlmConfigHistory> histories = llmConfigHistoryMapper.selectList(
                new LambdaQueryWrapper<LlmConfigHistory>()
                        .eq(LlmConfigHistory::getUserId, userId)
                        .eq(LlmConfigHistory::getIsDefault, 1)
        );
        
        for (LlmConfigHistory h : histories) {
            h.setIsDefault(0);
            llmConfigHistoryMapper.updateById(h);
        }
        
        // 设置新的默认
        LlmConfigHistory history = llmConfigHistoryMapper.selectById(id);
        if (history != null && history.getUserId().equals(userId)) {
            history.setIsDefault(1);
            llmConfigHistoryMapper.updateById(history);
        }
        
        return Result.success();
    }
}
