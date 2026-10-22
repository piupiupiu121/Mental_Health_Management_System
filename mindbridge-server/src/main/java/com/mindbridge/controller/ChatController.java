package com.mindbridge.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.entity.ConversationSession;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.mapper.ConversationSessionMapper;
import com.mindbridge.service.DeepSeekService;
import com.mindbridge.service.RAGService;
import com.mindbridge.service.RiskMonitoringService;
import com.mindbridge.service.risk.RiskDecision;
import com.mindbridge.util.AESUtil;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private DeepSeekService deepSeekService;

    @Autowired
    private RAGService ragService;

    @Autowired
    private RiskMonitoringService riskMonitoringService;

    @Autowired
    private ConversationSessionMapper sessionMapper;

    @Autowired
    private ConversationMessageMapper messageMapper;

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    /** 专用于 SSE 心跳，防止 AI 思考期间连接因长时间无数据被代理或浏览器断开。 */
    private static final ScheduledExecutorService SSE_HEARTBEAT_EXECUTOR =
            Executors.newScheduledThreadPool(2, runnable -> {
                Thread thread = new Thread(runnable, "mindbridge-sse-heartbeat");
                thread.setDaemon(true);
                return thread;
            });

    // ========== 公共方法 ==========

    private Long getCurrentUserId(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return jwtUtil.getUserIdFromToken(bearerToken.substring(7));
        }
        return null;
    }

    private Long requireUserId(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (userId == null) {
            throw new RuntimeException("用户未登录或 Token 已过期");
        }
        return userId;
    }

    /**
     * 风险监测失败不能影响用户正常对话，因此单独捕获异常并记录日志。
     */
    private RiskDecision monitorRisk(Long userId, Long sessionId, Long messageId, String content) {
        try {
            return riskMonitoringService.evaluateAndRecord(userId, sessionId, messageId, content);
        } catch (Exception e) {
            log.error("[风险监测] 处理失败: sessionId={}, messageId={}, error={}",
                    sessionId, messageId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 高风险意图不仅需要生成预警，也需要约束本轮 AI 回复的危机响应方式。
     */
    private String appendRiskGuardrail(String systemPrompt, RiskDecision decision) {
        if (decision == null || !decision.alertRequired() || !"high".equals(decision.riskLevel())) {
            return systemPrompt;
        }
        return systemPrompt + """

                【危机响应强制要求】
                当前用户可能存在高风险意图，请优先确认用户此刻是否安全，表达关心但不要做诊断。
                如果存在紧急危险，明确建议用户立即联系身边可信任的人、拨打当地急救电话或前往就近医院急诊，
                并提供心理援助热线。不要提供具体自伤或伤人方法，不要承诺平台会立即救援，不要用说教或审问式语气。
                """;
    }

    // ========== API 接口 ==========

    @GetMapping("/sessions")
    public Result<List<Map<String, Object>>> getSessions(HttpServletRequest request) {
        try {
            Long userId = requireUserId(request);
            LambdaQueryWrapper<ConversationSession> wrapper = new LambdaQueryWrapper<ConversationSession>()
                    .eq(ConversationSession::getUserId, userId)
                    .ne(ConversationSession::getStatus, "hidden")
                    .orderByDesc(ConversationSession::getStartTime);
            List<ConversationSession> sessions = sessionMapper.selectList(wrapper);
            List<Map<String, Object>> list = sessions.stream().map(s -> {
                Map<String, Object> m = new HashMap<>();
                m.put("id", s.getId());
                m.put("title", s.getSessionTitle() != null ? s.getSessionTitle() : "新的疏导对话");
                m.put("lastMessage", "");
                m.put("updatedAt", s.getStartTime() != null ? s.getStartTime().toString() : "");
                m.put("messageCount", s.getMessageCount() != null ? s.getMessageCount() : 0);
                return m;
            }).collect(Collectors.toList());
            return Result.success(list);
        } catch (RuntimeException e) {
            return Result.error(401, e.getMessage());
        }
    }

    @PostMapping("/new-session")
    public Result<Map<String, Object>> newSession(HttpServletRequest request) {
        try {
            Long userId = requireUserId(request);
            ConversationSession session = new ConversationSession();
            session.setUserId(userId);
            session.setSessionTitle("新的疏导对话");
            session.setStatus("active");
            session.setMessageCount(0);
            session.setStartTime(LocalDateTime.now());
            sessionMapper.insert(session);
            Map<String, Object> result = new HashMap<>();
            result.put("id", session.getId());
            result.put("title", session.getSessionTitle());
            result.put("lastMessage", "");
            result.put("updatedAt", session.getStartTime() != null ? session.getStartTime().toString() : "");
            return Result.success(result);
        } catch (RuntimeException e) {
            return Result.error(401, e.getMessage());
        }
    }

    @GetMapping("/messages/{sessionId}")
    public Result<List<Map<String, Object>>> getMessages(@PathVariable Long sessionId, HttpServletRequest request) {
        try {
            Long userId = requireUserId(request);
            ConversationSession session = sessionMapper.selectById(sessionId);
            if (session == null || !session.getUserId().equals(userId)) {
                return Result.error(403, "无权访问该会话");
            }
            LambdaQueryWrapper<ConversationMessage> wrapper = new LambdaQueryWrapper<ConversationMessage>()
                    .eq(ConversationMessage::getSessionId, sessionId)
                    .orderByAsc(ConversationMessage::getCreateTime);
            List<ConversationMessage> msgs = messageMapper.selectList(wrapper);
            List<Map<String, Object>> list = msgs.stream().map(msg -> {
                Map<String, Object> m = new HashMap<>();
                m.put("id", msg.getId());
                m.put("sessionId", msg.getSessionId());
                m.put("role", msg.getRole());
                String plainContent = AESUtil.decrypt(msg.getContent());
                m.put("content", plainContent != null ? plainContent : msg.getContent());
                m.put("timestamp", msg.getCreateTime() != null ? msg.getCreateTime().toString() : "");
                m.put("emotionTags", msg.getEmotionLabel() != null
                        ? Collections.singletonList(msg.getEmotionLabel()) : null);
                return m;
            }).collect(Collectors.toList());
            return Result.success(list);
        } catch (RuntimeException e) {
            return Result.error(401, e.getMessage());
        }
    }

    /**
     * 同步发送消息并获取 AI 回复（已集成 RAG）
     */
    @PostMapping("/send")
    public Result<Map<String, Object>> sendMessage(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        try {
            Long userId = requireUserId(request);
            Long sessionId = Long.valueOf(body.get("sessionId").toString());
            String content = (String) body.get("content");
            String styleKey = (String) body.get("styleKey");
            if (content == null || content.trim().isEmpty()) {
                return Result.error(400, "消息内容不能为空");
            }

            ConversationSession session = sessionMapper.selectById(sessionId);
            if (session == null || !session.getUserId().equals(userId)) {
                return Result.error(403, "无效的会话");
            }

            // 保存用户消息
            ConversationMessage userMsg = new ConversationMessage();
            userMsg.setSessionId(sessionId);
            userMsg.setUserId(userId);
            userMsg.setRole("user");
            userMsg.setContent(AESUtil.encrypt(content));
            userMsg.setCreateTime(LocalDateTime.now());
            messageMapper.insert(userMsg);
            RiskDecision riskDecision = monitorRisk(userId, sessionId, userMsg.getId(), content);

            // 获取系统提示词
            log.info("[Chat] 已接收用户消息: length={}", content.length());
            String systemPrompt = deepSeekService.getSystemPromptByStyle(styleKey);
            systemPrompt = appendRiskGuardrail(systemPrompt, riskDecision);
            log.info("[Chat] 基础 System Prompt 长度: {} 字符", systemPrompt.length());

            // RAG 检索增强
            try {
                log.info("[Chat] 开始 RAG 检索...");
                List<String> knowledge = ragService.retrieve(content, 3);
                if (knowledge != null && !knowledge.isEmpty()) {
                    log.info("[Chat] RAG 检索到 {} 条相关文档，正在注入 System Prompt", knowledge.size());
                    StringBuilder ragContext = new StringBuilder();
                    ragContext.append("\n\n【可参考的心理学知识】\n");
                    ragContext.append("以下是与用户问题相关的专业心理学知识，请你务必在回复中引用其中至少一条具体方法或技巧，\n");
                    ragContext.append("并给出可操作的步骤。禁止只给出空泛的安慰或共情，必须结合知识提供实质性帮助。\n");
                    ragContext.append("【重要】请务必在回复中引用“可参考的心理学知识”中的至少一条具体方法，并给出可操作的步骤。禁止只给出空泛的安慰或共情。\n\n");
                    for (int i = 0; i < knowledge.size(); i++) {
                        ragContext.append("--- 知识 ").append(i + 1).append(" ---\n");
                        ragContext.append(knowledge.get(i));
                        if (i < knowledge.size() - 1) {
                            ragContext.append("\n\n");
                        }
                    }
                    systemPrompt = systemPrompt + ragContext.toString();
                    log.info("[Chat] 增强后 System Prompt 总长度: {} 字符", systemPrompt.length());
                } else {
                    log.warn("[Chat] RAG 检索结果为空（知识库中未找到相关内容）");
                }
            } catch (Exception e) {
                log.error("[Chat] RAG 检索异常: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            }

            // 构建对话历史
            List<Map<String, String>> history = new ArrayList<>();
            history.add(Map.of("role", "system", "content", systemPrompt));

            LambdaQueryWrapper<ConversationMessage> msgWrapper = new LambdaQueryWrapper<ConversationMessage>()
                    .eq(ConversationMessage::getSessionId, sessionId)
                    .orderByAsc(ConversationMessage::getCreateTime);
            List<ConversationMessage> msgList = messageMapper.selectList(msgWrapper);
            for (ConversationMessage msg : msgList) {
                String msgContent = AESUtil.decrypt(msg.getContent());
                history.add(Map.of(
                        "role", msg.getRole().equals("user") ? "user" : "assistant",
                        "content", msgContent != null ? msgContent : msg.getContent()
                ));
            }

            // 调用 AI
            String aiContent = deepSeekService.chat(history);

            // 保存 AI 回复
            ConversationMessage aiMsg = new ConversationMessage();
            aiMsg.setSessionId(sessionId);
            aiMsg.setUserId(userId);
            aiMsg.setRole("assistant");
            aiMsg.setContent(AESUtil.encrypt(aiContent));
            aiMsg.setCreateTime(LocalDateTime.now());
            messageMapper.insert(aiMsg);

            // 更新会话
            session.setMessageCount(session.getMessageCount() != null ? session.getMessageCount() + 2 : 2);
            if (session.getSessionTitle() == null || session.getSessionTitle().equals("新的疏导对话")) {
                String title = content.length() > 20 ? content.substring(0, 20) + "..." : content;
                session.setSessionTitle(title);
            }
            sessionMapper.updateById(session);

            Map<String, Object> result = new HashMap<>();
            result.put("id", aiMsg.getId());
            result.put("sessionId", aiMsg.getSessionId());
            result.put("role", aiMsg.getRole());
            result.put("content", aiContent);
            result.put("timestamp", aiMsg.getCreateTime() != null ? aiMsg.getCreateTime().toString() : "");
            result.put("emotionTags", null);
            return Result.success(result);

        } catch (RuntimeException e) {
            return Result.error(401, e.getMessage());
        }
    }

    /**
     * 流式发送消息（模拟流式：同步获取完整回复后逐字推送）
     */
    @PostMapping(value = "/send-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter sendMessageStream(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        Long userId;
        Long sessionId;
        String content;
        String styleKey;

        try {
            userId = requireUserId(request);
            sessionId = Long.valueOf(body.get("sessionId").toString());
            content = (String) body.get("content");
            styleKey = (String) body.get("styleKey");
        } catch (Exception e) {
            return createErrorEmitter(e.getMessage());
        }

        if (content == null || content.trim().isEmpty()) {
            return createErrorEmitter("消息内容不能为空");
        }

        Long finalUserId = userId;
        Long finalSessionId = sessionId;
        String finalContent = content;
        String finalStyleKey = styleKey;

        // 验证会话归属
        ConversationSession session = sessionMapper.selectById(finalSessionId);
        if (session == null || !session.getUserId().equals(finalUserId)) {
            return createErrorEmitter("无效的会话");
        }

        // 保存用户消息
        ConversationMessage userMsg = new ConversationMessage();
        userMsg.setSessionId(finalSessionId);
        userMsg.setUserId(finalUserId);
        userMsg.setRole("user");
        userMsg.setContent(AESUtil.encrypt(finalContent));
        userMsg.setCreateTime(LocalDateTime.now());
        messageMapper.insert(userMsg);
        RiskDecision riskDecision = monitorRisk(finalUserId, finalSessionId, userMsg.getId(), finalContent);

        // 更新会话标题
        if (session.getSessionTitle() == null || session.getSessionTitle().equals("新的疏导对话")) {
            String title = finalContent.length() > 20 ? finalContent.substring(0, 20) + "..." : finalContent;
            session.setSessionTitle(title);
            sessionMapper.updateById(session);
        }

        // 构建 RAG 增强的 System Prompt
        String systemPrompt = appendRiskGuardrail(
                deepSeekService.getSystemPromptByStyle(finalStyleKey), riskDecision);
        try {
            List<String> knowledge = ragService.retrieve(finalContent, 3);
            if (knowledge != null && !knowledge.isEmpty()) {
                StringBuilder ragContext = new StringBuilder();
                ragContext.append("\n\n【可参考的心理学知识】\n");
                ragContext.append("以下是与用户问题相关的专业心理学知识，请你务必在回复中引用其中至少一条具体方法或技巧，并给出可操作的步骤。\n\n");
                for (int i = 0; i < knowledge.size(); i++) {
                    ragContext.append("--- 知识 ").append(i + 1).append(" ---\n");
                    ragContext.append(knowledge.get(i));
                    if (i < knowledge.size() - 1) ragContext.append("\n\n");
                }
                systemPrompt = systemPrompt + ragContext.toString();
            }
        } catch (Exception e) {
            log.error("[Stream] RAG 检索异常", e);
        }

        // 构建对话历史
        List<Map<String, String>> history = new ArrayList<>();
        history.add(Map.of("role", "system", "content", systemPrompt));
        LambdaQueryWrapper<ConversationMessage> msgWrapper = new LambdaQueryWrapper<ConversationMessage>()
                .eq(ConversationMessage::getSessionId, finalSessionId)
                .orderByAsc(ConversationMessage::getCreateTime);
        List<ConversationMessage> msgList = messageMapper.selectList(msgWrapper);
        for (ConversationMessage msg : msgList) {
            String msgContent = AESUtil.decrypt(msg.getContent());
            history.add(Map.of(
                    "role", msg.getRole().equals("user") ? "user" : "assistant",
                    "content", msgContent != null ? msgContent : msg.getContent()
            ));
        }

                // 设置超时：0L 表示永不超时（避免长回复/慢网络时中途断开）；如需上限可改为 300000L（5 分钟）
        SseEmitter emitter = new SseEmitter(0L);

        // 客户端断开 / 出错 / 超时标记：用于逐字循环中提前终止无意义的发送
        AtomicBoolean disconnected = new AtomicBoolean(false);
        AtomicBoolean streamFinished = new AtomicBoolean(false);
        emitter.onCompletion(() -> {
            disconnected.set(true);
            streamFinished.set(true);
        });
        emitter.onError(e -> {
            disconnected.set(true);
            streamFinished.set(true);
        });
        emitter.onTimeout(() -> {
            disconnected.set(true);
            streamFinished.set(true);
        });

        ScheduledFuture<?> heartbeatFuture = SSE_HEARTBEAT_EXECUTOR.scheduleAtFixedRate(() -> {
            if (disconnected.get() || streamFinished.get()) {
                return;
            }
            try {
                emitter.send(SseEmitter.event()
                        .name("heartbeat")
                        .data(Map.of("heartbeat", true), MediaType.APPLICATION_JSON));
            } catch (Exception e) {
                disconnected.set(true);
            }
        }, 0, 15, TimeUnit.SECONDS);

        // 异步线程：使用同步 chat 方法获取完整回复，然后逐字发送
        new Thread(() -> {
            try {
                // 调用稳定可靠的同步方法
                String fullReply = deepSeekService.chat(history);

                if (fullReply == null || fullReply.isBlank()) {
                    throw new RuntimeException("AI 生成回复为空，请重试");
                }

                // 逐字发送（打字机效果）；客户端断开则立即停止
                for (int i = 0; i < fullReply.length(); i++) {
                    if (disconnected.get()) {
                        log.warn("[Stream] 客户端已断开，停止推送（进度 {}/{}）", i, fullReply.length());
                        break;
                    }
                    String token = String.valueOf(fullReply.charAt(i));
                    try {
                        emitter.send(SseEmitter.event()
                                .name("delta")
                                .data(Map.of("delta", token), MediaType.APPLICATION_JSON));
                    } catch (IOException e) {
                        log.warn("[Stream] 发送失败（客户端断开），停止推送: {}", e.getMessage());
                        disconnected.set(true);
                        break;
                    }
                    try {
                        Thread.sleep(30);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        log.warn("[Stream] 推送线程被中断");
                        break;
                    }
                }

                // 先把完整回复落库，再发送结束标记，避免前端释放连接时丢失回复。
                ConversationMessage aiMsg = new ConversationMessage();
                aiMsg.setSessionId(finalSessionId);
                aiMsg.setUserId(finalUserId);
                aiMsg.setRole("assistant");
                aiMsg.setContent(AESUtil.encrypt(fullReply));
                aiMsg.setCreateTime(LocalDateTime.now());
                messageMapper.insert(aiMsg);

                // 更新会话消息计数
                ConversationSession sess = sessionMapper.selectById(finalSessionId);
                if (sess != null) {
                    sess.setMessageCount(sess.getMessageCount() != null ? sess.getMessageCount() + 2 : 2);
                    sessionMapper.updateById(sess);
                }

                // 发送结束标记（客户端未断开才发送）
                if (!disconnected.get()) {
                    try {
                        emitter.send(SseEmitter.event().name("done").data("[DONE]"));
                    } catch (IOException e) {
                        log.warn("[Stream] 发送 [DONE] 失败（客户端断开）: {}", e.getMessage());
                        disconnected.set(true);
                    }
                }

                // 正常结束
                try {
                    emitter.complete();
                } catch (Exception ignored) {}
            } catch (Exception e) {
                log.error("[Stream] 流式输出异常: {} - {}", e.getClass().getSimpleName(), e.getMessage());
                // 尝试向客户端发送友好的错误消息（客户端可能已断开，失败则忽略）
                String friendly = buildFriendlyError(e);
                try {
                    emitter.send(SseEmitter.event().data("[ERROR] " + friendly));
                } catch (Exception ignored) {}
                try {
                    // 已经以 SSE 格式返回错误，不能再触发 /error 派发，否则会转换为 JSON 并产生二次异常。
                    emitter.complete();
                } catch (Exception ignored) {}
            } finally {
                streamFinished.set(true);
                heartbeatFuture.cancel(true);
            }
        }).start();

        return emitter;
    }

    /**
     * 将异常转换为对用户友好的错误提示
     */
    private String buildFriendlyError(Exception e) {
        String msg = e.getMessage();
        if (msg == null || msg.isBlank()) {
            return "生成回复失败，请重试";
        }
        String lower = msg.toLowerCase(Locale.ROOT);
        if (lower.contains("timeout") || lower.contains("timed out")) {
            return "生成回复超时，请重试";
        }
        if (lower.contains("connection") || lower.contains("socket")) {
            return "连接 AI 服务失败，请重试";
        }
        if (lower.contains("429") || lower.contains("rate limit")) {
            return "AI 服务繁忙，请稍后重试";
        }
        return msg.length() > 100 ? msg.substring(0, 100) + "..." : msg;
    }

    /** 快速创建一个包含错误信息的 SseEmitter */
    private SseEmitter createErrorEmitter(String message) {
        SseEmitter emitter = new SseEmitter(0L);
        try {
            emitter.send(SseEmitter.event().data("[ERROR] " + message));
        } catch (Exception ignored) {}
        emitter.complete();
        return emitter;
    }

    // ========== 其他接口保持不变 ==========

    @PostMapping("/end-session")
    public Result<Void> endSession(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        try {
            Long userId = requireUserId(request);
            Long sessionId = Long.valueOf(body.get("sessionId").toString());
            ConversationSession session = sessionMapper.selectById(sessionId);
            if (session == null || !session.getUserId().equals(userId)) {
                return Result.error(403, "无效的会话");
            }
            LambdaUpdateWrapper<ConversationSession> updateWrapper = new LambdaUpdateWrapper<ConversationSession>()
                    .eq(ConversationSession::getId, sessionId)
                    .eq(ConversationSession::getUserId, userId)
                    .set(ConversationSession::getStatus, "closed")
                    .set(ConversationSession::getEndTime, LocalDateTime.now());
            sessionMapper.update(null, updateWrapper);
            return Result.success();
        } catch (RuntimeException e) {
            return Result.error(401, e.getMessage());
        }
    }

    @PutMapping("/sessions/{sessionId}/hide")
    public Result<Void> hideSession(@PathVariable Long sessionId, HttpServletRequest request) {
        try {
            Long userId = requireUserId(request);
            ConversationSession session = sessionMapper.selectById(sessionId);
            if (session == null || !session.getUserId().equals(userId)) {
                return Result.error(403, "无效的会话");
            }
            LambdaUpdateWrapper<ConversationSession> updateWrapper = new LambdaUpdateWrapper<ConversationSession>()
                    .eq(ConversationSession::getId, sessionId)
                    .eq(ConversationSession::getUserId, userId)
                    .set(ConversationSession::getStatus, "hidden");
            sessionMapper.update(null, updateWrapper);
            return Result.success();
        } catch (RuntimeException e) {
            return Result.error(401, e.getMessage());
        }
    }

    @PostMapping("/satisfaction")
    public Result<Void> submitSatisfaction(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        try {
            Long userId = requireUserId(request);
            Long sessionId = Long.valueOf(body.get("sessionId").toString());
            String rating = (String) body.get("rating");
            if (rating == null) {
                return Result.error(400, "评价不能为空");
            }
            int satisfactionValue;
            switch (rating) {
                case "helpful": satisfactionValue = 3; break;
                case "neutral": satisfactionValue = 2; break;
                case "unhelpful": satisfactionValue = 1; break;
                default: return Result.error(400, "无效的评价");
            }
            ConversationSession session = sessionMapper.selectById(sessionId);
            if (session == null || !session.getUserId().equals(userId)) {
                return Result.error(403, "无效的会话");
            }
            LambdaUpdateWrapper<ConversationSession> updateWrapper = new LambdaUpdateWrapper<ConversationSession>()
                    .eq(ConversationSession::getId, sessionId)
                    .eq(ConversationSession::getUserId, userId)
                    .set(ConversationSession::getSatisfaction, satisfactionValue);
            sessionMapper.update(null, updateWrapper);
            return Result.success();
        } catch (RuntimeException e) {
            return Result.error(401, e.getMessage());
        }
    }
}