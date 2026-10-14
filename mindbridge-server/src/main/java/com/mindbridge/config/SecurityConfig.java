package com.mindbridge.config;

import org.springframework.beans.factory.annotation.Autowired;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security 安全配置
 * 配置无状态认证、放行登录注册接口、添加 JWT 过滤器
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthFilter jwtAuthFilter;

    /** 需要放行的接口路径（无需认证） */
    private static final String[] PERMIT_ALL_PATHS = {
            "/api/user/captcha",
            "/api/user/login",
            "/api/user/register",
            "/api/user/send-email-code",
            // SseEmitter 流式接口，内部已通过 requireUserId() 自行验证 JWT
            "/api/chat/send-stream",
            // WebSocket 握手：真实身份在 STOMP CONNECT 帧内通过 JWT 校验
            "/ws/**"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http

            // 关闭 CSRF（前后端分离不需要）
            .csrf(csrf -> csrf.disable())
            // 无状态会话（不创建 Session）
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // 配置接口权限
            .authorizeHttpRequests(auth -> auth
                // SSE 完成后的 ASYNC 派发和容器错误页不再重复鉴权；首次 REQUEST 仍需经过权限规则。
                .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                .requestMatchers("/error").permitAll()
                // 放行登录注册等公开接口
                .requestMatchers(PERMIT_ALL_PATHS).permitAll()
                // 管理端：仅管理员可访问（RBAC）
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // 预警模块：仅心理疏导师 / 数据管理员可访问（RBAC）
                .requestMatchers("/api/alert/**").hasAnyRole("COUNSELOR", "ADMIN")
                // 人工跟进模块：仅心理疏导师 / 数据管理员可访问（RBAC）
                .requestMatchers("/api/followup/**").hasAnyRole("COUNSELOR", "ADMIN")
                // 个人工作统计：仅心理疏导师 / 数据管理员可访问（RBAC）
                .requestMatchers("/api/work-statistics", "/api/work-statistics/**").hasAnyRole("COUNSELOR", "ADMIN")
                // 其余接口需要认证
                .anyRequest().authenticated()
            )
            // 添加 JWT 过滤器（在 UsernamePasswordAuthenticationFilter 之前执行）
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * BCrypt 密码编码器
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
