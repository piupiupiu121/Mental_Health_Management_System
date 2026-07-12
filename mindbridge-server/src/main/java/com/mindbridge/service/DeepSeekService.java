package com.mindbridge.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindbridge.config.DeepSeekProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * DeepSeek 大模型对话服务
 * 使用 RestTemplate 调用 OpenAI 兼容的聊天补全 API
 */
@Service
public class DeepSeekService {

    @Autowired
    private DeepSeekProperties deepSeekProperties;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 发送对话消息到 DeepSeek API 并获取回复
     *
     * @param messages 历史消息列表，每项包含 role 和 content
     * @return AI 回复文本
     */
    public String chat(List<Map<String, String>> messages) {
        String url = deepSeekProperties.getBaseUrl() + "/chat/completions";

        // 构建请求体
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", deepSeekProperties.getModel());
        requestBody.put("messages", messages);
        requestBody.put("temperature", 0.7);
        requestBody.put("max_tokens", 2000);

        // 设置请求头：DeepSeek 要求 Authorization: Bearer <api-key>
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String apiKey = deepSeekProperties.getApiKey();
        if (!org.springframework.util.StringUtils.hasText(apiKey)) {
            throw new IllegalStateException("DeepSeek API Key 未配置，请在 application.yml 中设置 deepseek.api-key");
        }
        headers.set("Authorization", "Bearer " + apiKey);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.POST, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful() && response.hasBody()) {
                // 解析 JSON 响应，捕获可能的解析异常
                try {
                    JsonNode root = objectMapper.readTree(response.getBody());
                    String content = root.path("choices")
                            .get(0)
                            .path("message")
                            .path("content")
                            .asText();
                    return content;
                } catch (JsonProcessingException e) {
                    throw new RuntimeException("解析 DeepSeek API 响应 JSON 失败：" + e.getMessage(), e);
                }
            }

            // 非 2xx：分级提示
            HttpStatusCode status = response.getStatusCode();
            String body = response.hasBody() ? response.getBody() : "";
            if (status == HttpStatusCode.valueOf(401) || status == HttpStatusCode.valueOf(403)) {
                throw new RuntimeException(
                        "调用 DeepSeek API 认证失败(" + status + ")：请检查 deepseek.api-key 是否配置正确、是否已过期/被撤销。响应体：" + body);
            }
            throw new RuntimeException("调用 DeepSeek API 失败(" + status + ")：" + body);

        } catch (RestClientException e) {
            // 网络错误 / 超时等
            throw new RuntimeException("调用 DeepSeek API 网络异常：" + e.getMessage(), e);
        }
    }
}