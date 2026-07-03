package com.mindbridge.controller;

import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.Result;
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

    private static final String[] GREETINGS = {
        "\u6211\u80FD\u611F\u53D7\u5230\u4F60\u73B0\u5728\u7684\u60C5\u7EEA\uFF0C\u53EF\u4EE5\u5177\u4F53\u8BF4\u8BF4\u662F\u4EC0\u4E48\u4E8B\u60C5\u8BA9\u4F60\u6709\u8FD9\u79CD\u611F\u89C9\u5417\uFF1F",
        "\u542C\u8D77\u6765\u8FD9\u786E\u5B9E\u8BA9\u4F60\u611F\u5230\u56F0\u6270\u3002\u6709\u65F6\u5019\u628A\u5FC3\u91CC\u7684\u8BDD\u8BF4\u51FA\u6765\uFF0C\u672C\u8EAB\u5C31\u662F\u4E00\u79CD\u91CA\u653E\u3002",
        "\u6211\u7406\u89E3\u4F60\u7684\u611F\u53D7\u3002\u9762\u5BF9\u8FD9\u6837\u7684\u60C5\u51B5\uFF0C\u4F60\u5DF2\u7ECF\u505A\u5F97\u5F88\u597D\u4E86\u3002",
        "\u4F60\u7684\u611F\u53D7\u662F\u5B8C\u5168\u6B63\u5E38\u7684\u3002\u8BA9\u6211\u4EEC\u4E00\u8D77\u6765\u5206\u6790\u4E00\u4E0B\uFF0C\u770B\u770B\u6709\u4EC0\u4E48\u65B9\u5F0F\u53EF\u4EE5\u5E2E\u52A9\u4F60\u3002",
        "\u611F\u8C22\u4F60\u613F\u610F\u5206\u4EAB\u8FD9\u4E9B\u3002\u8FD9\u79CD\u52C7\u6C14\u662F\u6539\u53D8\u7684\u7B2C\u4E00\u6B65\u3002",
        "\u4ECE\u4F60\u7684\u63CF\u8FF0\u4E2D\uFF0C\u6211\u80FD\u611F\u53D7\u5230\u4F60\u5F88\u5728\u4E4E\u4ED6\u4EBA\u7684\u611F\u53D7\u3002",
        "\u5F88\u597D\uFF0C\u4F60\u80FD\u6E05\u695A\u5730\u8868\u8FBE\u81EA\u5DF1\u7684\u611F\u53D7\uFF0C\u8FD9\u662F\u5F88\u68D2\u7684\u80FD\u529B\u3002",
        "\u6211\u5EFA\u8BAE\u4F60\u53EF\u4EE5\u5C1D\u8BD5\u4E00\u4E9B\u653E\u677E\u6280\u5DE7\uFF0C\u6BD4\u5982Deep\u547C\u5438\u6216\u8005\u6B63\u5FF5\u51A5\u60F3\u3002",
        "\u4E0D\u8981\u5BF9\u81EA\u5DF1\u592A\u523B\u523B\u3002\u6211\u4EEC\u90FD\u662F\u5728\u4E0D\u65AD\u5B66\u4E60\u548C\u6210\u957F\u7684\u8FC7\u7A0B\u4E2D\u3002",
        "\u4F60\u5DF2\u7ECF\u5F88\u52C7\u6562\u4E86\uFF0C\u613F\u610F\u9762\u5BF9\u81EA\u5DF1\u7684\u5185\u5FC3\u3002\u8FD9\u5C31\u662F\u6700\u597D\u7684\u5F00\u59CB\u3002"
    };

    private static final String[][] EMOTION_TAGS = {
        {"\u7126\u8651"},
        {"\u538B\u529B"},
        {"\u60C5\u7EEA\u4F4E\u843D"},
        {"\u4EBA\u9645\u5173\u7CFB"},
        {"\u81EA\u6211\u6210\u957F"},
        {"\u7126\u8651", "\u538B\u529B"},
        {"\u60C5\u7EEA\u6CE2\u52A8"},
    };

    private ChatMessage generateAiReply(long sessionId) {
        int idx = new Random().nextInt(GREETINGS.length);
        int tagIdx = new Random().nextInt(EMOTION_TAGS.length);
        ChatMessage msg = new ChatMessage(msgIdSeq.incrementAndGet(), sessionId, "ai", GREETINGS[idx]);
        msg.emotionTags = Arrays.asList(EMOTION_TAGS[tagIdx]);
        return msg;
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
        ChatMessage aiMsg = generateAiReply(sessionId);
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
