package com.mindbridge.controller;

import com.mindbridge.service.AppointmentCommunicationService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.AppointmentCommunicationDetailVO;
import com.mindbridge.vo.Result;
import com.mindbridge.vo.UnreadCountVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

/** 预约在线沟通 REST 接口。 */
@RestController
@RequestMapping("/api/appointment-comm")
public class AppointmentCommunicationController {

    @Autowired
    private AppointmentCommunicationService communicationService;

    @Autowired
    private JwtUtil jwtUtil;

    @GetMapping("/unread-count")
    public Result<UnreadCountVO> unreadCount(HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        return Result.success(new UnreadCountVO(communicationService.countUnread(user.userId(), user.role())));
    }

    @GetMapping("/{appointmentId}/messages")
    public Result<AppointmentCommunicationDetailVO> messages(@PathVariable Long appointmentId,
                                                              HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        return Result.success(communicationService.getDetail(appointmentId, user.userId(), user.role()));
    }

    @PostMapping("/{appointmentId}/read")
    public Result<Integer> markRead(@PathVariable Long appointmentId, HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        return Result.success(communicationService.markRead(appointmentId, user.userId(), user.role()));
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
