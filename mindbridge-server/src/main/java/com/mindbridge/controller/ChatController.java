package com.mindbridge.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.entity.ConversationSession;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.mapper.ConversationSessionMapper;
import com.mindbridge.service.DeepSeekService;
import com.mindbridge.util.AESUtil;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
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
        // 不允许使用测试默认值，JWT 失效时直接返回 null 由调用方处理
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
     * 获取当前用户的活跃会话列表
     */
    @GetMapping("/sessions")
    public Result<List<Map<String, Object>>> getSessions(HttpServletRequest request) {
        try {
            Long userId = requireUserId(request);

            LambdaQueryWrapper<ConversationSession> wrapper = new LambdaQueryWrapper<ConversationSession>()
                    .eq(ConversationSession::getUserId, userId)
                    .eq(ConversationSession::getStatus, "active")
                    .orderByDesc(ConversationSession::getStartTime);

            List<ConversationSession> sessions = sessionMapper.selectList(wrapper);

            List<Map<String, Object>> list = sessions.stream().map(s -> {
                Map<String, Object> m = new HashMap<>();
                m.put("id", s.getId());
                m.put("title", s.getSessionTitle() != null ? s.getSessionTitle() : "新的疏导对话");
                m.put("lastMessage", ""); // 前端展示用，暂不查询
                m.put("updatedAt", s.getStartTime() != null ? s.getStartTime().toString() : "");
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

            // 校验会话归属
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
                // AES 解密后返回前端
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

            // 校验会话存在且归属于当前用户
            ConversationSession session = sessionMapper.selectById(sessionId);
            if (session == null || !session.getUserId().equals(userId)) {
                return Result.error(403, "无效的会话");
            }

            // 1. 保存用户消息（AES 加密）
            ConversationMessage userMsg = new ConversationMessage();
            userMsg.setSessionId(sessionId);
            userMsg.setUserId(userId);
            userMsg.setRole("user");
            userMsg.setContent(AESUtil.encrypt(content));
            userMsg.setCreateTime(LocalDateTime.now());
            messageMapper.insert(userMsg);

            // 2. 构建对话历史并调用 DeepSeek API
            List<Map<String, String>> history = new ArrayList<>();
            history.add(Map.of("role", "system", "content",
                    deepSeekService.getSystemPromptByStyle(styleKey)));

            // 查询该会话所有消息（解密后放入历史）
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

            // 3. 获取 AI 回复
            String aiContent = deepSeekService.chat(history);

            // 4. 保存 AI 回复（AES 加密）
            ConversationMessage aiMsg = new ConversationMessage();
            aiMsg.setSessionId(sessionId);
            aiMsg.setUserId(userId);
            aiMsg.setRole("assistant");
            aiMsg.setContent(AESUtil.encrypt(aiContent));
            aiMsg.setCreateTime(LocalDateTime.now());
            messageMapper.insert(aiMsg);

            // 5. 更新会话的 messageCount 和 sessionTitle
            session.setMessageCount(session.getMessageCount() != null ? session.getMessageCount() + 2 : 2);
            if (session.getSessionTitle() == null || session.getSessionTitle().equals("新的疏导对话")) {
                String title = content.length() > 20 ? content.substring(0, 20) + "..." : content;
                session.setSessionTitle(title);
            }
            sessionMapper.updateById(session);

            // 6. 返回 AI 回复（明文）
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

            // 校验归属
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

            // 转换满意度（前端传的 rating 值：helpful/neutral/unhelpful）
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

            // 校验归属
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
