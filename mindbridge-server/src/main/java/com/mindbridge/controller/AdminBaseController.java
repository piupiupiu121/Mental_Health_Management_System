package com.mindbridge.controller;

import com.mindbridge.service.AdminOperationLogService;
import com.mindbridge.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;

/** 管理端控制器公共能力。 */
public abstract class AdminBaseController {

    @Autowired
    protected JwtUtil jwtUtil;

    @Autowired
    protected AdminOperationLogService adminOperationLogService;

    protected Long currentAdminId(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (!StringUtils.hasText(bearerToken) || !bearerToken.startsWith("Bearer ")) {
            throw new IllegalArgumentException("未登录");
        }
        return jwtUtil.getUserIdFromToken(bearerToken.substring(7));
    }

    protected void recordOperation(Long adminId, HttpServletRequest request, String module,
                                   String action, String targetType, Long targetId, String summary) {
        adminOperationLogService.record(adminId, module, action, targetType, targetId,
                truncate(summary, 500), clientIp(request), truncate(request.getHeader("User-Agent"), 500),
                true, null);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String truncate(String value, int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}