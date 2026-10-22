package com.mindbridge.controller;

import com.mindbridge.dto.AlertQualityFeedbackRequest;
import com.mindbridge.dto.CounselorTransferRequest;
import com.mindbridge.service.AlertService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.AlertSessionVO;
import com.mindbridge.vo.AlertStatsVO;
import com.mindbridge.vo.AlertVO;
import com.mindbridge.vo.CounselorTransferTargetVO;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 预警记录控制器（疏导师端「预警工作台」/「脱敏会话查看」）
 */
@RestController
@RequestMapping("/api/alert")
public class AlertController {

    @Autowired
    private AlertService alertService;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * 从请求头中提取当前登录用户 ID
     */
    private Long getCurrentUserId(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return jwtUtil.getUserIdFromToken(bearerToken.substring(7));
        }
        throw new RuntimeException("未登录");
    }

    /**
     * 从请求头中提取当前登录用户角色。
     */
    private String getCurrentUserRole(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return jwtUtil.getRoleFromToken(bearerToken.substring(7));
        }
        throw new RuntimeException("未登录");
    }

    /**
     * GET /api/alert/list?status=&riskLevel=&keyword=
     * 预警列表（脱敏），按风险等级排序
     */
    @GetMapping("/list")
    public Result<List<AlertVO>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String riskLevel,
            @RequestParam(required = false) String keyword,
            HttpServletRequest request) {
        return Result.success(alertService.listAlerts(counselorScope(request), status, riskLevel, keyword));
    }

    /**
     * GET /api/alert/stats
     * 预警工作台统计卡片
     */
    @GetMapping("/stats")
    public Result<AlertStatsVO> stats(HttpServletRequest request) {
        return Result.success(alertService.getStats(counselorScope(request)));
    }

    /**
     * GET /api/alert/{id}/session
     * 脱敏会话详情（预警信息 + 关联会话消息时间线）
     */
    @GetMapping("/{id}/session")
    public Result<AlertSessionVO> sessionDetail(@PathVariable Long id, HttpServletRequest request) {
        Long requesterId = getCurrentUserId(request);
        String requesterRole = getCurrentUserRole(request);
        return Result.success(alertService.getSessionDetail(id, requesterId, requesterRole));
    }

    /**
     * POST /api/alert/{id}/quality-feedback
     * 接警疏导师提交误报或有效反馈。
     */
    @PostMapping("/{id}/quality-feedback")
    public Result<Void> qualityFeedback(@PathVariable Long id,
                                        @Valid @RequestBody AlertQualityFeedbackRequest body,
                                        HttpServletRequest request) {
        Long counselorId = getCurrentUserId(request);
        alertService.submitQualityFeedback(id, counselorId, body);
        return Result.success();
    }
    /**
     * POST /api/alert/{id}/claim
     * 接警：认领预警到当前疏导师名下
     */
    @PostMapping("/{id}/claim")
    public Result<AlertVO> claim(@PathVariable Long id, HttpServletRequest request) {
        Long counselorId = getCurrentUserId(request);
        return Result.success(alertService.claimAlert(id, counselorId));
    }

    /** 可转介的目标疏导师列表。 */
    @GetMapping("/transfer-targets")
    public Result<List<CounselorTransferTargetVO>> transferTargets(HttpServletRequest request) {
        return Result.success(alertService.listTransferTargets(getCurrentUserId(request)));
    }

    /** 将处理中的案例转介给其他疏导师。 */
    @PostMapping("/{id}/transfer")
    public Result<Void> transfer(@PathVariable Long id,
                                 @Valid @RequestBody CounselorTransferRequest body,
                                 HttpServletRequest request) {
        alertService.transferAlert(id, getCurrentUserId(request), body);
        return Result.success();
    }

    private Long counselorScope(HttpServletRequest request) {
        String role = getCurrentUserRole(request);
        return "counselor".equalsIgnoreCase(role) ? getCurrentUserId(request) : null;
    }
}
