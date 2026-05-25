package com.autoreview.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.autoreview.service.LlmService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * LLM 大模型服务实现（OpenAI 兼容 API）
 * 支持云端模型（OpenAI、DeepSeek 等）和本地模型（NovaMax/Ollama 等）
 */
@Slf4j
@Service
public class LlmServiceImpl implements LlmService {

    @Override
    public String chat(String baseUrl, String apiKey, String model,
                       List<Map<String, String>> messages,
                       int maxTokens, double temperature) {
        try {
            // 确保 baseUrl 以 /v1 结尾
            String chatUrl = baseUrl;
            if (!chatUrl.endsWith("/v1")) {
                if (chatUrl.endsWith("/")) {
                    chatUrl = chatUrl + "v1";
                } else {
                    chatUrl = chatUrl + "/v1";
                }
            }
            chatUrl = chatUrl + "/chat/completions";

            URL url = new URL(chatUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(300000); // 5 分钟超时（生成脚本可能较慢）
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");

            // 设置 Authorization header（如果 apiKey 不为空且不是占位符）
            if (apiKey != null && !apiKey.isEmpty() && !"not-needed".equals(apiKey)) {
                conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            }

            // 构建请求体
            JSONObject requestBody = new JSONObject();
            requestBody.put("model", model);
            requestBody.put("messages", messages);
            requestBody.put("max_tokens", maxTokens);
            requestBody.put("temperature", temperature);

            // 发送请求
            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = requestBody.toJSONString().getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            // 读取响应
            int responseCode = conn.getResponseCode();
            String responseBody;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            responseCode >= 400 ? conn.getErrorStream() : conn.getInputStream(),
                            StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                responseBody = sb.toString();
            }

            if (responseCode != 200) {
                log.error("LLM API 调用失败: HTTP {}, response: {}", responseCode, responseBody);
                throw new RuntimeException("LLM API 调用失败: HTTP " + responseCode + " - " + responseBody);
            }

            // 解析响应
            JSONObject responseJson = JSON.parseObject(responseBody);
            JSONArray choices = responseJson.getJSONArray("choices");
            if (choices != null && !choices.isEmpty()) {
                JSONObject firstChoice = choices.getJSONObject(0);
                JSONObject message = firstChoice.getJSONObject("message");
                if (message != null) {
                    return message.getString("content");
                }
            }

            throw new RuntimeException("LLM 返回了空响应");

        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用 LLM 失败: baseUrl={}, model={}", baseUrl, model, e);
            throw new RuntimeException("调用 LLM 失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> testConnection(String baseUrl, String apiKey, String model) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 发送一个简单的测试消息
            List<Map<String, String>> messages = List.of(
                    Map.of("role", "user", "content", "Hi, reply with just 'OK'")
            );

            String response = chat(baseUrl, apiKey, model, messages, 50, 0.0);

            result.put("success", true);
            result.put("message", "连接成功，模型响应: " + (response.length() > 50 ? response.substring(0, 50) + "..." : response));
            result.put("model", model);
            result.put("baseUrl", baseUrl);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "连接失败: " + e.getMessage());
            result.put("model", model);
            result.put("baseUrl", baseUrl);
        }
        return result;
    }
}
