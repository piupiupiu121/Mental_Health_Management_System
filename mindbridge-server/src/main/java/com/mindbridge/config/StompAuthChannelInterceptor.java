package com.mindbridge.config;

import com.mindbridge.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * STOMP 连接鉴权拦截器
 * 浏览器原生 WebSocket 无法携带自定义请求头，JWT 通过 CONNECT 帧的 Authorization 头发送，
 * 校验通过后将 StompPrincipal 绑定到会话；后续消息与私有目的地订阅均以该身份为准。
 */
@Slf4j
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = accessor.getFirstNativeHeader("Authorization");
            if (StringUtils.hasText(token) && token.startsWith("Bearer ")) {
                token = token.substring(7);
            }
            if (!StringUtils.hasText(token)) {
                throw new IllegalArgumentException("WebSocket 未提供登录凭证");
            }
            if (!jwtUtil.validateToken(token)) {
                throw new IllegalArgumentException("WebSocket 登录凭证无效或已过期");
            }
            Long userId = jwtUtil.getUserIdFromToken(token);
            String username = jwtUtil.getUsernameFromToken(token);
            String role = jwtUtil.getRoleFromToken(token);
            accessor.setUser(new StompPrincipal(userId, username, role));
            log.debug("WebSocket 连接鉴权通过: userId={}, role={}", userId, role);
        }
        return message;
    }
}
