package com.mindbridge.controller;

import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.Result;
import com.mindbridge.service.DeepSeekService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * AI \u5BF9\u8BDD\u758F\u5BFC\u63A7\u5236\u5668
 * \u63D0\u4F9B\u4F1A\u8BDD\u7BA1\u7406\u3001\u6D88\u606F\u53D1\u9001\u3001\u6EE1\u610F\u5EA6\u8BC4\u4EF7\u7B49\u63A5\u53E3
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private DeepSeekService deepSeekService;

    // ========== \u5185\u5B58\u5B58\u50A8 ==========
    private final ConcurrentHashMap<Long, ChatSession> sessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, List<ChatMessage>> messagesMap = new ConcurrentHashMap<>();
    private final AtomicLong sessionIdSeq = new AtomicLong(100);
    private final AtomicLong msgIdSeq = new AtomicLong(1000);

    // ========== \u5185\u90E8\u7C7B ==========
    static class ChatSession {
        public long id;
        public String title;
        public String lastMessage;
        public String updatedAt;
        public boolean ended;
        public ChatSession() {}
        public ChatSession(long id, String title) {
            this.id = id;
            this.title = title;
            this.lastMessage = "";
            this.updatedAt = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            this.ended = false;
        }
    }

    static class ChatMessage {
        public long id;
        public long sessionId;
        public String role; // "user" | "ai"
        public String content;
        public String timestamp;
        public List<String> emotionTags;
        public ChatMessage() {}
        public ChatMessage(long id, long sessionId, String role, String content) {
            this.id = id;
            this.sessionId = sessionId;
            this.role = role;
            this.content = content;
            this.timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            this.emotionTags = null;
        }
    }

    // ========== \u516C\u5171\u65B9\u6CD5 ==========
    private Long getCurrentUserId(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return jwtUtil.getUserIdFromToken(bearerToken.substring(7));
        }
        return 1L; // \u6D4B\u8BD5\u73AF\u5883\u9ED8\u8BA4\u7528\u6237
    }

    // ========== API \u63A5\u53E3 ==========

    /**
     * GET /api/chat/sessions
     * \u83B7\u53D6\u5F53\u524D\u7528\u6237\u7684\u4F1A\u8BDD\u5217\u8868
     */
    @GetMapping("/sessions")
    public Result<List<Map<String, Object>>> getSessions(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        List<Map<String, Object>> list = sessions.values().stream()
            .map(s -> {
                Map<String, Object> m = new HashMap<>();
                m.put("id", s.id);
                m.put("title", s.title);
                m.put("lastMessage", s.lastMessage);
                m.put("updatedAt", s.updatedAt);
                return m;
            })
            .collect(Collectors.toList());
        // \u6309\u66F4\u65B0\u65F6\u95F4\u5012\u5E8F
        list.sort((a, b) -> ((String)b.get("updatedAt")).compareTo((String)a.get("updatedAt")));
        return Result.success(list);
    }

    /**
     * POST /api/chat/new-session
     * \u65B0\u5EFA\u4E00\u4E2A\u758F\u5BFC\u4F1A\u8BDD
     */
    @PostMapping("/new-session")
    public Result<Map<String, Object>> newSession(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        long id = sessionIdSeq.incrementAndGet();
        ChatSession session = new ChatSession(id, "\u65B0\u7684\u758F\u5BFC\u5BF9\u8BDD");
        sessions.put(id, session);
        messagesMap.put(id, new ArrayList<>());

        Map<String, Object> result = new HashMap<>();
        result.put("id", id);
        result.put("title", session.title);
        result.put("lastMessage", "");
        result.put("updatedAt", session.updatedAt);
        return Result.success(result);
    }

    /**
     * GET /api/chat/messages/{sessionId}
     * \u83B7\u53D6\u6307\u5B9A\u4F1A\u8BDD\u7684\u6D88\u606F\u5217\u8868
     */
    @GetMapping("/messages/{sessionId}")
    public Result<List<Map<String, Object>>> getMessages(@PathVariable Long sessionId) {
        List<ChatMessage> msgs = messagesMap.getOrDefault(sessionId, new ArrayList<>());
        List<Map<String, Object>> list = msgs.stream().map(msg -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", msg.id);
            m.put("sessionId", msg.sessionId);
            m.put("role", msg.role);
            m.put("content", msg.content);
            m.put("timestamp", msg.timestamp);
            m.put("emotionTags", msg.emotionTags);
            return m;
        }).collect(Collectors.toList());
        return Result.success(list);
    }

    /**
     * POST /api/chat/send
     * \u53D1\u9001\u6D88\u606F\u5E76\u83B7\u53D6AI\u56DE\u590D
     */
    @PostMapping("/send")
    public Result<Map<String, Object>> sendMessage(@RequestBody Map<String, Object> body) {
        Long sessionId = Long.valueOf(body.get("sessionId").toString());
        String content = (String) body.get("content");

        // \u4FDD\u5B58\u7528\u6237\u6D88\u606F
        ChatMessage userMsg = new ChatMessage(msgIdSeq.incrementAndGet(), sessionId, "user", content);
        messagesMap.computeIfAbsent(sessionId, k -> new ArrayList<>()).add(userMsg);

        // \u66F4\u65B0\u4F1A\u8BDD\u4FE1\u606F
        ChatSession session = sessions.get(sessionId);
        if (session != null) {
            session.lastMessage = content;
            if (session.title.equals("\u65B0\u7684\u758F\u5BFC\u5BF9\u8BDD")) {
                session.title = content.length() > 20 ? content.substring(0, 20) + "..." : content;
            }
            session.updatedAt = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }

        // \u751F\u6210AI\u56DE\u590D
        // Build conversation history and call DeepSeek API
        List<Map<String, String>> history = new ArrayList<>();
        history.add(Map.of("role", "system", "content",
            "You are MindBridge, a professional psychological counseling AI assistant. You are good at listening, empathizing, and giving warm, constructive advice. Please keep a patient, gentle, and professional tone."));

        List<ChatMessage> msgList = messagesMap.getOrDefault(sessionId, new ArrayList<>());
        for (ChatMessage msg : msgList) {
            history.add(Map.of(
                "role", msg.role.equals("user") ? "user" : "assistant",
                "content", msg.content
            ));
        }

        // Call DeepSeek API for AI reply
        String aiContent = deepSeekService.chat(history);
        ChatMessage aiMsg = new ChatMessage(msgIdSeq.incrementAndGet(), sessionId, "ai", aiContent);
        messagesMap.get(sessionId).add(aiMsg);

        // \u8FD4\u56DE\u7ED3\u679C
        Map<String, Object> result = new HashMap<>();
        result.put("id", aiMsg.id);
        result.put("sessionId", aiMsg.sessionId);
        result.put("role", aiMsg.role);
        result.put("content", aiMsg.content);
        result.put("timestamp", aiMsg.timestamp);
        result.put("emotionTags", aiMsg.emotionTags);
        return Result.success(result);
    }

    /**
     * POST /api/chat/end-session
     * \u7ED3\u675F\u6307\u5B9A\u4F1A\u8BDD
     */
    @PostMapping("/end-session")
    public Result<Void> endSession(@RequestBody Map<String, Object> body) {
        Long sessionId = Long.valueOf(body.get("sessionId").toString());
        ChatSession session = sessions.get(sessionId);
        if (session != null) {
            session.ended = true;
        }
        return Result.success();
    }

    /**
     * POST /api/chat/satisfaction
     * \u63D0\u4EA4\u6EE1\u610F\u5EA6\u8BC4\u4EF7
     */
    @PostMapping("/satisfaction")
    public Result<Void> submitSatisfaction(@RequestBody Map<String, Object> body) {
        // \u4EC5\u8BB0\u5F55\u65E5\u5FD7\uFF0C\u540E\u7EED\u53EF\u5B58\u5165\u6570\u636E\u5E93
        return Result.success();
    }
}
