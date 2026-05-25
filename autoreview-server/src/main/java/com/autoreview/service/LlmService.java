package com.autoreview.service;

import java.util.List;
import java.util.Map;

/**
 * LLM 大模型服务接口（OpenAI 兼容 API）
 */
public interface LlmService {

    /**
     * 调用 LLM 生成文本（同步）
     *
     * @param baseUrl   API 基础地址（如 https://api.openai.com/v1 或 http://127.0.0.1:1234/v1）
     * @param apiKey    API 密钥（本地模型可为空或 "not-needed"）
     * @param model     模型名称
     * @param messages  消息列表（OpenAI 格式）
     * @param maxTokens 最大 token 数
     * @param temperature 温度参数
     * @return LLM 返回的文本内容
     */
    String chat(String baseUrl, String apiKey, String model,
                List<Map<String, String>> messages,
                int maxTokens, double temperature);

    /**
     * 测试 LLM 连接是否可用
     *
     * @param baseUrl API 基础地址
     * @param apiKey  API 密钥
     * @param model   模型名称
     * @return 测试结果：success, message, model
     */
    Map<String, Object> testConnection(String baseUrl, String apiKey, String model);
}
