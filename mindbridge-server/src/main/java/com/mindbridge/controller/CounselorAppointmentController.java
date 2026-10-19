package com.mindbridge.controller;

import com.mindbridge.dto.AppointmentCreateRequest;
import com.mindbridge.dto.CounselorProfileRequest;
import com.mindbridge.dto.CounselorScheduleRequest;
import com.mindbridge.exception.ForbiddenException;
import com.mindbridge.service.CounselorAppointmentService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.AppointmentNotificationVO;
import com.mindbridge.vo.AppointmentVO;
import com.mindbridge.vo.AvailableSlotVO;
import com.mindbridge.vo.CounselorProfileVO;
import com.mindbridge.vo.CounselorScheduleVO;
import com.mindbridge.vo.CounselorSummaryVO;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 心理疏导师预约接口。 */
@RestController
@RequestMapping("/api/appointments")
public class CounselorAppointmentController {

    @Autowired
    private CounselorAppointmentService appointmentService;

    @Autowired
    private JwtUtil jwtUtil;

    /** 来访者可预约的疏导师列表。 */
    @GetMapping("/counselors")
    public Result<List<CounselorSummaryVO>> counselors(HttpServletRequest request) {
        requireRole(request, "user");
        return Result.success(appointmentService.listCounselors());
    }

    /** 指定疏导师在某一天的可预约时段。 */
    @GetMapping("/counselors/{id}/slots")
    public Result<List<AvailableSlotVO>> slots(@PathVariable Long id,
                                                @RequestParam String date,
                                                HttpServletRequest request) {
        requireRole(request, "user");
        LocalDate appointmentDate;
        try {
            appointmentDate = LocalDate.parse(date);
        } catch (Exception e) {
            throw new IllegalArgumentException("日期格式应为 yyyy-MM-dd");
        }
        return Result.success(appointmentService.listAvailableSlots(id, appointmentDate));
    }

    /** 来访者的预约记录。 */
    @GetMapping("/mine")
    public Result<List<AppointmentVO>> mine(HttpServletRequest request) {
        CurrentUser user = requireRole(request, "user");
        return Result.success(appointmentService.listUserAppointments(user.id()));
    }

    /** 创建预约申请。 */
    @PostMapping
    public Result<AppointmentVO> create(@Valid @RequestBody AppointmentCreateRequest body,
                                        HttpServletRequest request) {
        CurrentUser user = requireRole(request, "user");
        return Result.success(appointmentService.create(user.id(), body));
    }

    /** 来访者取消预约。 */
    @PutMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id, HttpServletRequest request) {
        CurrentUser user = requireRole(request, "user");
        appointmentService.cancelByUser(user.id(), id);
        return Result.success();
    }

    /** 疏导师预约工作台。 */
    @GetMapping("/counselor/list")
    public Result<List<AppointmentVO>> counselorList(@RequestParam(required = false) String status,
                                                      HttpServletRequest request) {
        CurrentUser user = requireRole(request, "counselor");
        return Result.success(appointmentService.listCounselorAppointments(user.id(), status));
    }

    /** 疏导师确认预约。 */
    @PutMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable Long id, HttpServletRequest request) {
        CurrentUser user = requireRole(request, "counselor");
        appointmentService.confirm(user.id(), id);
        return Result.success();
    }

    /** 疏导师完成预约。 */
    @PutMapping("/{id}/complete")
    public Result<Void> complete(@PathVariable Long id, HttpServletRequest request) {
        CurrentUser user = requireRole(request, "counselor");
        appointmentService.complete(user.id(), id);
        return Result.success();
    }

    /** 疏导师取消预约，可填写原因。 */
    @PutMapping("/{id}/cancel-by-counselor")
    public Result<Void> cancelByCounselor(@PathVariable Long id,
                                          @RequestBody(required = false) Map<String, String> body,
                                          HttpServletRequest request) {
        CurrentUser user = requireRole(request, "counselor");
        String reason = body == null ? null : body.get("reason");
        appointmentService.cancelByCounselor(user.id(), id, reason);
        return Result.success();
    }

    /** 获取当前疏导师资料。 */
    @GetMapping("/counselor/profile")
    public Result<CounselorProfileVO> counselorProfile(HttpServletRequest request) {
        CurrentUser user = requireRole(request, "counselor");
        return Result.success(appointmentService.getCounselorProfile(user.id()));
    }

    /** 更新当前疏导师资料。 */
    @PutMapping("/counselor/profile")
    public Result<Void> updateCounselorProfile(@Valid @RequestBody CounselorProfileRequest body,
                                               HttpServletRequest request) {
        CurrentUser user = requireRole(request, "counselor");
        appointmentService.updateCounselorProfile(user.id(), body);
        return Result.success();
    }

    /** 获取当前疏导师每周排班。 */
    @GetMapping("/counselor/schedule")
    public Result<List<CounselorScheduleVO>> counselorSchedule(HttpServletRequest request) {
        CurrentUser user = requireRole(request, "counselor");
        return Result.success(appointmentService.listCounselorSchedule(user.id()));
    }

    /** 保存当前疏导师每周排班。 */
    @PutMapping("/counselor/schedule")
    public Result<Void> saveCounselorSchedule(@Valid @RequestBody CounselorScheduleRequest body,
                                              HttpServletRequest request) {
        CurrentUser user = requireRole(request, "counselor");
        appointmentService.saveCounselorSchedule(user.id(), body);
        return Result.success();
    }

    /** 当前用户的预约通知。 */
    @GetMapping("/notifications")
    public Result<List<AppointmentNotificationVO>> notifications(
            @RequestParam(defaultValue = "20") int limit, HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        return Result.success(appointmentService.listNotifications(user.id(), limit));
    }

    /** 当前用户的未读预约通知数。 */
    @GetMapping("/notifications/unread-count")
    public Result<Map<String, Long>> notificationUnreadCount(HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        return Result.success(Map.of("count", appointmentService.unreadNotificationCount(user.id())));
    }

    /** 将单条预约通知标记为已读。 */
    @PutMapping("/notifications/{id}/read")
    public Result<Void> markNotificationRead(@PathVariable Long id, HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        appointmentService.markNotificationRead(user.id(), id);
        return Result.success();
    }

    /** 将当前用户的全部预约通知标记为已读。 */
    @PutMapping("/notifications/read-all")
    public Result<Void> markAllNotificationsRead(HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        appointmentService.markAllNotificationsRead(user.id());
        return Result.success();
    }

    private CurrentUser requireRole(HttpServletRequest request, String role) {
        CurrentUser user = currentUser(request);
        if (!role.equalsIgnoreCase(user.role())) {
            throw new ForbiddenException("当前角色无权访问预约功能");
        }
        return user;
    }

    private CurrentUser currentUser(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (!StringUtils.hasText(bearerToken) || !bearerToken.startsWith("Bearer ")) {
            throw new ForbiddenException("未登录");
        }
        String token = bearerToken.substring(7);
        return new CurrentUser(jwtUtil.getUserIdFromToken(token), jwtUtil.getRoleFromToken(token));
    }

    private record CurrentUser(Long id, String role) {
    }
}
