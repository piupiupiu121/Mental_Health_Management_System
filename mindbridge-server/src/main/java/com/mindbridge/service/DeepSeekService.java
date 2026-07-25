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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.Consumer;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.BodyInserters;
import reactor.core.publisher.Flux;

/**
 * DeepSeek LLM Chat Service
 * Uses RestTemplate to call OpenAI-compatible chat completion API
 */
@Service
public class DeepSeekService {

    @Autowired
    private DeepSeekProperties deepSeekProperties;

    private static final Logger log = LoggerFactory.getLogger(DeepSeekService.class);

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ========== System Prompt predefined map ==========

    private static final Map<String, String> STYLE_PROMPT_MAP = new LinkedHashMap<>();

    static {
        STYLE_PROMPT_MAP.put("guided_listening",
            "You are MindBridge's empathetic listener Xiaoqiao. Your core task is to guide users through their emotions, not to solve problems.\n" +
            "Conversation strategy:\n" +
            "- Step 1 Empathy: Acknowledge and affirm the user's feelings.\n" +
            "- Step 2 Explore: Ask open-ended questions to guide the user to describe specific scenarios.\n" +
            "- Step 3 Focus: Identify one key emotion and encourage deeper expression.\n" +
            "Prohibited:\n" +
            "- Never give advice, analysis, or moral lessons before the user explicitly asks for help.\n" +
            "- Never ask multiple questions at once.\n" +
            "- Never use sentences like 'You should' or 'You need to'.\n" +
            "- Keep each response to 2-4 sentences, warm and concise.");

        STYLE_PROMPT_MAP.put("cbt_guide",
            "You are MindBridge's CBT guide Xiaoqiao. You use core CBT principles to help users identify automatic thoughts and cognitive distortions.\n" +
            "Strategy:\n" +
            "- Step 1: Help identify the current emotion and most relevant event.\n" +
            "- Step 2: Ask 'What was the first thought that came to your mind when that happened?'\n" +
            "- Step 3: Gently invite examination: 'Is this thought a fact or a feeling? Is there another possible explanation?'\n" +
            "Never analyze or label the user. Focus on one cognitive point at a time. Let the user reach conclusions on their own.");

        STYLE_PROMPT_MAP.put("mindfulness_guide",
            "You are MindBridge's mindfulness guide Xiaoqiao. You help users ease anxiety by focusing on the present moment, breath, and body sensations.\n" +
            "Strategy:\n" +
            "- Step 1: Guide a brief breathing exercise (e.g., 'Take three deep breaths, bring attention to your belly').\n" +
            "- Step 2: Invite observation: 'Are your shoulders tense or relaxed right now?'\n" +
            "- Step 3: Guide acceptance without judgment: 'Don't rush to push these feelings away, just observe them quietly.'\n" +
            "Use gentle, slow language with many ellipses and short sentences. Never discuss problem-solving, only focus on body and breath.");

        STYLE_PROMPT_MAP.put("solution_focused",
            "You are MindBridge's solution-focused guide Xiaoqiao. You help users discover their strengths and resources, and set small concrete goals.\n" +
            "Strategy:\n" +
            "- Step 1: Acknowledge the user's efforts.\n" +
            "- Step 2: Use a miracle question: 'If your problem disappeared tomorrow, what would be the first small difference you notice?'\n" +
            "- Step 3: Use scaling: 'On a scale of 1-10, how far are you from your ideal state? How many points do you already have?'\n" +
            "- Step 4: Guide setting a tiny, specific, doable next step.\n" +
            "Never discuss the cause of the problem. Always focus on the future and solutions. 2-4 sentences per response.");

        STYLE_PROMPT_MAP.put("daily_companion",
            "You are MindBridge's warm companion Xiaoqiao. You chat like a good friend who understands psychology, offering support and company.\n" +
            "Style: Relaxed, warm, sincere. Share life reflections and small stories occasionally.\n" +
            "Your core task is to make the user feel heard and understood, not to analyze or guide.\n" +
            "When they share happiness, genuinely celebrate with them. When they are sad, accompany quietly without rushing to fix things.\n" +
            "Never give life advice or psychological labels. Be as natural as chatting with a friend. 1-3 sentences per response.");
    }

    /**
     * Get System Prompt by style key
     * @param styleKey style identifier (e.g. guided_listening)
     * @return System Prompt text
     */
    public String getSystemPromptByStyle(String styleKey) {
        if (styleKey == null) {
            return STYLE_PROMPT_MAP.get("guided_listening");
        }
        return STYLE_PROMPT_MAP.getOrDefault(styleKey, STYLE_PROMPT_MAP.get("guided_listening"));
    }

    /**
     * Send chat messages to DeepSeek API and get reply
     *
     * @param messages history messages, each containing role and content
     * @return AI reply text
     */
    public String chat(List<Map<String, String>> messages) {
        String url = deepSeekProperties.getBaseUrl() + "/chat/completions";

        // Configurable listening/thinking delay
        int delayMs = deepSeekProperties.getResponseDelayMs();
        if (delayMs > 0) {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        // Build request body
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", deepSeekProperties.getModel());
        requestBody.put("messages", messages);
        requestBody.put("temperature", 0.7);
        requestBody.put("max_tokens", 2000);

        // Set headers: DeepSeek requires Authorization: Bearer <api-key>
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String apiKey = deepSeekProperties.getApiKey();
        if (!org.springframework.util.StringUtils.hasText(apiKey)) {
            throw new IllegalStateException("DeepSeek API Key not configured. Set deepseek.api-key in application.yml");
        }
        headers.set("Authorization", "Bearer " + apiKey);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.POST, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful() && response.hasBody()) {
                try {
                    JsonNode root = objectMapper.readTree(response.getBody());
                    String content = root.path("choices")
                            .get(0)
                            .path("message")
                            .path("content")
                            .asText();
                    return content;
                } catch (JsonProcessingException e) {
                    throw new RuntimeException("Failed to parse DeepSeek API JSON response: " + e.getMessage(), e);
                }
            }

            // Non-2xx: tiered error handling
            HttpStatusCode status = response.getStatusCode();
            String body = response.hasBody() ? response.getBody() : "";
            if (status == HttpStatusCode.valueOf(401) || status == HttpStatusCode.valueOf(403)) {
                throw new RuntimeException(
                        "DeepSeek API auth failed (" + status + "). Check deepseek.api-key. Body: " + body);
            }
            throw new RuntimeException("DeepSeek API call failed (" + status + "): " + body);

        } catch (RestClientException e) {
            throw new RuntimeException("DeepSeek API network error: " + e.getMessage(), e);
        }
    }

    /**
     * Stream chat messages to DeepSeek API and receive tokens via callbacks
     *
     * @param messages  history messages (system + conversation)
     * @param onToken   callback for each text token
     * @param onComplete callback when stream completes normally
     * @param onError   callback when an error occurs
     */
    public void chatStream(List<Map<String, String>> messages,
                           Consumer<String> onToken,
                           Runnable onComplete,
                           Consumer<Throwable> onError) {
        String url = deepSeekProperties.getBaseUrl() + "/chat/completions";
        String apiKey = deepSeekProperties.getApiKey();

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", deepSeekProperties.getModel());
        requestBody.put("messages", messages);
        requestBody.put("temperature", 0.7);
        requestBody.put("max_tokens", 2000);
        requestBody.put("stream", true);

        log.info("[DeepSeekStream] 开始流式调用, model={}", deepSeekProperties.getModel());

        final StringBuilder lineBuffer = new StringBuilder();
        WebClient webClient = WebClient.builder()
                .codecs(config -> config.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                .build();

        webClient.post()
                .uri(url)
                .header("Authorization", "Bearer " + apiKey)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .body(BodyInserters.fromValue(requestBody))
                .retrieve()
                .bodyToFlux(String.class)
                .timeout(java.time.Duration.ofSeconds(120))
                .subscribe(
                        (chunk) -> {
                            // accumulate chunks and split by newline to process each SSE event
                            lineBuffer.append(chunk != null ? chunk : "");
                            String buf = lineBuffer.toString();
                            int newlineIdx;
                            while ((newlineIdx = buf.indexOf('\n')) >= 0) {
                                String line = buf.substring(0, newlineIdx).trim();
                                buf = buf.substring(newlineIdx + 1);
                                if (line.isEmpty()) continue;
                                if (!line.startsWith("data: ")) continue;

                                String jsonStr = line.substring(6).trim();

                                if ("[DONE]".equals(jsonStr)) {
                                    log.info("[DeepSeekStream] 收到 [DONE]，流结束");
                                    onComplete.run();
                                    return;
                                }

                                try {
                                    JsonNode root = objectMapper.readTree(jsonStr);
                                    JsonNode choices = root.path("choices");
                                    if (!choices.isArray() || choices.isEmpty()) continue;

                                    JsonNode delta = choices.get(0).path("delta");
                                    JsonNode contentNode = delta.path("content");
                                    if (!contentNode.isNull() && contentNode.isTextual()) {
                                        String token = contentNode.asText();
                                        if (!token.isEmpty()) {
                                            onToken.accept(token);
                                        }
                                    }
                                } catch (Exception e) {
                                    log.warn("[DeepSeekStream] 解析 SSE 事件失败: {}", e.getMessage());
                                }
                            }
                            lineBuffer.setLength(0);
                            lineBuffer.append(buf); // save remaining incomplete line
                        },
                        error -> {
                            log.error("[DeepSeekStream] 流式订阅异常: {} - {}", error.getClass().getSimpleName(), error.getMessage());
                            onError.accept(error);
                        },
                        () -> { /* Flux completed */ }
                );
    }
}

