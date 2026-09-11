package com.mindbridge.controller;

import com.mindbridge.service.CommunicationService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.CommunicationDetailVO;
import com.mindbridge.vo.CommunicationThreadVO;
import com.mindbridge.vo.Result;
import com.mindbridge.vo.UnreadCountVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 在线沟通 REST 控制器（历史消息 / 已读 / 未读数 / 会话列表）
 */
@RestController
@RequestMapping("/api/comm")
public class CommunicationController {

    @Autowired
    private CommunicationService communicationService;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * GET /api/comm/unread-count
     * 当前用户未读消息数（导航角标）
     */
    @GetMapping("/unread-count")
    public Result<UnreadCountVO> unreadCount(HttpServletRequest request) {
        CurrentUser current = currentUser(request);
        return Result.success(new UnreadCountVO(communicationService.countUnread(current.userId, current.role)));
    }

    /**
     * GET /api/comm/my-threads
     * 来访者端：我的沟通会话列表
     */
    @GetMapping("/my-threads")
    public Result<List<CommunicationThreadVO>> myThreads(HttpServletRequest request) {
        CurrentUser current = currentUser(request);
        if (!"user".equals(current.role)) {
            return Result.error("仅来访者可查看我的沟通会话");
        }
        return Result.success(communicationService.listVisitorThreads(current.userId));
    }

    /**
     * GET /api/comm/{alertId}/messages
     * 获取某预警的沟通详情（校验参与者）
     */
    @GetMapping("/{alertId}/messages")
    public Result<CommunicationDetailVO> messages(@PathVariable Long alertId, HttpServletRequest request) {
        CurrentUser current = currentUser(request);
        return Result.success(communicationService.getDetail(alertId, current.userId, current.role));
    }

    /**
     * POST /api/comm/{alertId}/read
     * 标记该会话中对方发来的消息为已读
     */
    @PostMapping("/{alertId}/read")
    public Result<Integer> markRead(@PathVariable Long alertId, HttpServletRequest request) {
        CurrentUser current = currentUser(request);
        return Result.success(communicationService.markRead(alertId, current.userId, current.role));
    }

    private CurrentUser currentUser(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            String token = bearerToken.substring(7);
            return new CurrentUser(jwtUtil.getUserIdFromToken(token), jwtUtil.getRoleFromToken(token));
        }
        throw new IllegalArgumentException("未登录");
    }

    private record CurrentUser(Long userId, String role) {
    }
}
