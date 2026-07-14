package com.mindbridge.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.entity.ConversationSession;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.mapper.ConversationSessionMapper;
import com.mindbridge.service.DeepSeekService;
import com.mindbridge.service.RAGService;
import com.mindbridge.util.AESUtil;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AI 对话疏导控制器
 * 使用 MyBatis-Plus 操作 MySQL 持久化存储
 */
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
    private ConversationSessionMapper sessionMapper;

    @Autowired
    private ConversationMessageMapper messageMapper;

    // ========== 公共方法 ==========

    /**
     * 从 JWT 中获取当前用户 ID
     */
    private Long getCurrentUserId(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return jwtUtil.getUserIdFromToken(bearerToken.substring(7));
        }
        return null;
    }

    /**
     * 校验当前用户并返回，如果未登录则返回错误
     */
    private Long requireUserId(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (userId == null) {
            throw new RuntimeException("用户未登录或 Token 已过期");
        }
        return userId;
    }

    // ========== API 接口 ==========

    /**
     * GET /api/chat/sessions
     * 获取当前用户的活跃会话列表（过滤掉状态为 hidden 的会话）
     */
    @GetMapping("/sessions")
    public Result<List<Map<String, Object>>> getSessions(HttpServletRequest request) {
        try {
            Long userId = requireUserId(request);

            LambdaQueryWrapper<ConversationSession> wrapper = new LambdaQueryWrapper<ConversationSession>()
                    .eq(ConversationSession::getUserId, userId)
                    .ne(ConversationSession::getStatus, "hidden")   // 过滤已隐藏的会话
                    .orderByDesc(ConversationSession::getStartTime);

            List<ConversationSession> sessions = sessionMapper.selectList(wrapper);

            List<Map<String, Object>> list = sessions.stream().map(s -> {
                Map<String, Object> m = new HashMap<>();
                m.put("id", s.getId());
                m.put("title", s.getSessionTitle() != null ? s.getSessionTitle() : "新的疏导对话");
                m.put("lastMessage", "");   // 可根据需要查询最后一条消息
                m.put("updatedAt", s.getStartTime() != null ? s.getStartTime().toString() : "");
                m.put("messageCount", s.getMessageCount() != null ? s.getMessageCount() : 0);
                return m;
            }).collect(Collectors.toList());

            return Result.success(list);
        } catch (RuntimeException e) {
            return Result.error(401, e.getMessage());
        }
    }

    /**
     * POST /api/chat/new-session
     * 新建一个疏导会话
     */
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

    /**
     * GET /api/chat/messages/{sessionId}
     * 获取指定会话的消息列表（解密后返回）
     */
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
     * POST /api/chat/send
     * 发送消息并获取 AI 回复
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

            // 构建 System Prompt（RAG 增强）
            String systemPrompt = deepSeekService.getSystemPromptByStyle(styleKey);
            try {
                java.util.List<String> knowledge = ragService.retrieve(content, 3);
                if (knowledge != null && !knowledge.isEmpty()) {
                    String ragContext = String.join("\n---\n", knowledge);
                    systemPrompt = systemPrompt + "\n\n【可参考的心理学知识】\n" + ragContext;
                }
            } catch (Exception e) {
                LoggerFactory.getLogger(ChatController.class).warn("RAG retrieval failed: {}", e.getMessage());
            }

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
     * POST /api/chat/end-session
     * 结束指定会话
     */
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

    /**
     * PUT /api/chat/sessions/{sessionId}/hide
     * 软删除（隐藏）指定会话，将 status 更新为 "hidden"
     */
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

    /**
     * POST /api/chat/satisfaction
     * 提交满意度评价
     */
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
                case "helpful":
                    satisfactionValue = 3;
                    break;
                case "neutral":
                    satisfactionValue = 2;
                    break;
                case "unhelpful":
                    satisfactionValue = 1;
                    break;
                default:
                    return Result.error(400, "无效的评价");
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