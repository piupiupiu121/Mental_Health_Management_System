package com.mindbridge.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindbridge.config.DeepSeekProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class DeepSeekStreamService {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekStreamService.class);

    @Autowired
    private DeepSeekProperties deepSeekProperties;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final WebClient webClient;

    public DeepSeekStreamService() {
        this.webClient = WebClient.builder()
                .codecs(config -> config.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                .build();
    }

    /**
     * 定义流式回调接口
     */
    public interface StreamCallback {
        void onDelta(String delta);
        void onComplete();
        void onError(Throwable t);
    }

    /**
     * 使用 WebClient 流式调用 DeepSeek API，逐块推送增量文本
     *
     * @param messages 对话历史（包含 system prompt）
     * @param callback 回调：onDelta / onComplete / onError
     */
    public void chatStream(List<Map<String, String>> messages, StreamCallback callback) {
        String url = deepSeekProperties.getBaseUrl() + "/chat/completions";
        String apiKey = deepSeekProperties.getApiKey();

        Map<String, Object> requestBody = new ConcurrentHashMap<>();
        requestBody.put("model", deepSeekProperties.getModel());
        requestBody.put("messages", messages);
        requestBody.put("temperature", 0.7);
        requestBody.put("max_tokens", 2000);
        requestBody.put("stream", true);

        log.info("[Stream] 开始流式调用 DeepSeek API, model={}", deepSeekProperties.getModel());

        webClient.post()
                .uri(url)
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(BodyInserters.fromValue(requestBody))
                .retrieve()
                .bodyToFlux(String.class)
                .timeout(Duration.ofSeconds(120))
                .doOnError(callback::onError)
                .subscribe(
                        rawLine -> {
                            // SSE 格式: data: {...}
                            if (rawLine == null || rawLine.isEmpty()) return;

                            // 过滤掉非 data 行（如 keep-alive 注释行 ": ..."）
                            if (!rawLine.startsWith("data: ")) return;

                            String jsonStr = rawLine.substring(6).trim();

                            // 遇到 [DONE] 终止标记
                            if ("[DONE]".equals(jsonStr)) {
                                log.info("[Stream] 收到 [DONE] 标记，流结束");
                                callback.onComplete();
                                return;
                            }

                            try {
                                JsonNode root = objectMapper.readTree(jsonStr);
                                JsonNode choices = root.path("choices");
                                if (!choices.isArray() || choices.isEmpty()) return;

                                JsonNode delta = choices.get(0).path("delta");

                                // 优先提取 content（跳过 reasoning_content 深度思考内容）
                                JsonNode contentNode = delta.path("content");
                                if (!contentNode.isNull() && contentNode.isTextual()) {
                                    String content = contentNode.asText();
                                    if (!content.isEmpty()) {
                                        callback.onDelta(content);
                                    }
                                }
                            } catch (JsonProcessingException e) {
                                // 忽略个别 SSE 事件解析失败
                                log.warn("[Stream] 解析 SSE 行失败: {}", e.getMessage());
                            }
                        },
                        error -> {
                            log.error("[Stream] 流式调用异常: {} - {}", error.getClass().getSimpleName(), error.getMessage());
                            callback.onError(error);
                        }
                );
    }
}
