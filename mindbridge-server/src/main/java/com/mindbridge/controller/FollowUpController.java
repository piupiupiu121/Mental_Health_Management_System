package com.mindbridge.controller;

import com.mindbridge.dto.CloseCaseRequest;
import com.mindbridge.dto.EscalateRequest;
import com.mindbridge.dto.FollowUpRequest;
import com.mindbridge.dto.ReturnVisitRequest;
import com.mindbridge.service.FollowUpService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.FollowUpCaseVO;
import com.mindbridge.vo.FollowUpRecordVO;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 人工跟进控制器（疏导师端「人工跟进」）
 */
@RestController
@RequestMapping("/api/followup")
public class FollowUpController {

    @Autowired
    private FollowUpService followUpService;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * GET /api/followup/cases
     * 我的跟进案例列表
     */
    @GetMapping("/cases")
    public Result<List<FollowUpCaseVO>> cases(HttpServletRequest request) {
        CurrentUser current = currentUser(request);
        return Result.success(followUpService.listMyCases(current.userId, current.role));
    }

    /**
     * GET /api/followup/{alertId}/records
     * 案例跟进记录时间线
     */
    @GetMapping("/{alertId}/records")
    public Result<List<FollowUpRecordVO>> records(@PathVariable Long alertId, HttpServletRequest request) {
        CurrentUser current = currentUser(request);
        return Result.success(followUpService.listRecords(alertId, current.userId, current.role));
    }

    /**
     * POST /api/followup/{alertId}/follow-up
     * 填写跟进记录（可选安排回访时间 remindAt）
     */
    @PostMapping("/{alertId}/follow-up")
    public Result<FollowUpRecordVO> addFollowUp(@PathVariable Long alertId,
                                                @Valid @RequestBody FollowUpRequest body,
                                                HttpServletRequest request) {
        CurrentUser current = currentUser(request);
        return Result.success(followUpService.addFollowUp(alertId, current.userId, current.role, body));
    }

    /**
     * POST /api/followup/{alertId}/return-visit
     * 完成回访
     */
    @PostMapping("/{alertId}/return-visit")
    public Result<FollowUpRecordVO> completeReturnVisit(@PathVariable Long alertId,
                                                        @Valid @RequestBody ReturnVisitRequest body,
                                                        HttpServletRequest request) {
        CurrentUser current = currentUser(request);
        return Result.success(followUpService.completeReturnVisit(alertId, current.userId, current.role, body));
    }

    /**
     * POST /api/followup/{alertId}/escalate
     * 转介升级（专业医院 / 危机热线）
     */
    @PostMapping("/{alertId}/escalate")
    public Result<FollowUpRecordVO> escalate(@PathVariable Long alertId,
                                             @Valid @RequestBody EscalateRequest body,
                                             HttpServletRequest request) {
        CurrentUser current = currentUser(request);
        return Result.success(followUpService.escalate(alertId, current.userId, current.role, body));
    }

    /**
     * POST /api/followup/{alertId}/close
     * 结案
     */
    @PostMapping("/{alertId}/close")
    public Result<FollowUpRecordVO> closeCase(@PathVariable Long alertId,
                                              @Valid @RequestBody CloseCaseRequest body,
                                              HttpServletRequest request) {
        CurrentUser current = currentUser(request);
        return Result.success(followUpService.closeCase(alertId, current.userId, current.role, body));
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
