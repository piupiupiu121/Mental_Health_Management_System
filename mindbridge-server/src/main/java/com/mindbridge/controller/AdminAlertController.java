package com.mindbridge.controller;

import com.mindbridge.dto.AdminAssignAlertRequest;
import com.mindbridge.dto.AdminResolveAlertRequest;
import com.mindbridge.service.AdminAlertService;
import com.mindbridge.vo.AdminAlertDetailVO;
import com.mindbridge.vo.AdminAlertStatsVO;
import com.mindbridge.vo.AdminAlertVO;
import com.mindbridge.vo.AlertQualityStatsVO;
import com.mindbridge.vo.PageResult;
import com.mindbridge.vo.ShadowEvaluationVO;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** 管理端预警监管与案例调度。 */
@RestController
@RequestMapping("/api/admin/alerts")
public class AdminAlertController extends AdminBaseController {

    @Autowired
    private AdminAlertService adminAlertService;

    @GetMapping
    public Result<PageResult<AdminAlertVO>> list(
            @RequestParam(required = false) String riskLevel,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long counselorId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(adminAlertService.list(riskLevel, status, counselorId, keyword,
                parseDate(startDate), parseDate(endDate), page, size));
    }

    @GetMapping("/stats")
    public Result<AdminAlertStatsVO> stats() {
        return Result.success(adminAlertService.stats());
    }

    @GetMapping("/quality-stats")
    public Result<AlertQualityStatsVO> qualityStats(@RequestParam(defaultValue = "30") int days) {
        return Result.success(adminAlertService.qualityStats(days));
    }

    @GetMapping("/shadow-evaluation")
    public Result<ShadowEvaluationVO> shadowEvaluation(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(required = false) String riskIntent,
            @RequestParam(required = false) String modelName,
            @RequestParam(required = false) String promptVersion,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(adminAlertService.shadowEvaluation(
                days, riskIntent, modelName, promptVersion, page, size));
    }

    @GetMapping("/{id}")
    public Result<AdminAlertDetailVO> detail(@PathVariable Long id) {
        return Result.success(adminAlertService.detail(id));
    }

    @PostMapping("/{id}/assign")
    public Result<Void> assign(@PathVariable Long id,
                               @Valid @RequestBody AdminAssignAlertRequest body,
                               HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        AdminAlertDetailVO before = adminAlertService.detail(id);
        adminAlertService.assign(id, body.getCounselorId(), adminId, body.getReason());
        recordOperation(adminId, request, "预警监管", before.getCounselorId() == null ? "指派案例" : "转派案例",
                "alert", id, "案例 " + id + " 分配给疏导师 " + body.getCounselorId());
        return Result.success();
    }

    @PostMapping("/{id}/close")
    public Result<Void> close(@PathVariable Long id,
                              @Valid @RequestBody AdminResolveAlertRequest body,
                              HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        adminAlertService.close(id, adminId, body.getReason());
        recordOperation(adminId, request, "预警监管", "结案", "alert", id, "管理员结案：" + body.getReason());
        return Result.success();
    }

    @PostMapping("/{id}/ignore")
    public Result<Void> ignore(@PathVariable Long id,
                               @Valid @RequestBody AdminResolveAlertRequest body,
                               HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        adminAlertService.ignore(id, adminId, body.getReason());
        recordOperation(adminId, request, "预警监管", "忽略预警", "alert", id, "管理员忽略：" + body.getReason());
        return Result.success();
    }

    private LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) return null;
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new IllegalArgumentException("日期格式应为 yyyy-MM-dd");
        }
    }
}