package com.mindbridge.controller;

import com.mindbridge.entity.AssessmentQuestion;
import com.mindbridge.entity.PsychologicalAssessment;
import com.mindbridge.service.AssessmentService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 心理测评控制器
 */
@RestController
@RequestMapping("/api/assessment")
public class AssessmentController {

    @Autowired
    private AssessmentService assessmentService;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * 从请求头获取当前登录用户ID
     */
    private Long getCurrentUserId(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return jwtUtil.getUserIdFromToken(bearerToken.substring(7));
        }
        throw new RuntimeException("未登录");
    }

    /**
     * GET /api/assessment/questions?scaleType=PHQ-9
     * 获取量表题目列表
     */
    @GetMapping("/questions")
    public Result<List<AssessmentQuestion>> getQuestions(
            @RequestParam String scaleType) {
        List<AssessmentQuestion> questions = assessmentService.getQuestions(scaleType);
        return Result.success(questions);
    }

    /**
     * POST /api/assessment/submit
     * 提交测评答案
     */
    @PostMapping("/submit")
    public Result<PsychologicalAssessment> submitAssessment(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        String scaleType = (String) body.get("scaleType");
        @SuppressWarnings("unchecked")
        List<Map<String, Integer>> answers = (List<Map<String, Integer>>) body.get("answers");
        int completionTime = ((Number) body.getOrDefault("completionTime", 0)).intValue();

        PsychologicalAssessment record = assessmentService.submitAssessment(
                userId, scaleType, answers, completionTime);
        return Result.success(record);
    }

    /**
     * GET /api/assessment/history?scaleType=PHQ-9
     * 获取用户某量表的历史测评记录
     */
    @GetMapping("/history")
    public Result<List<PsychologicalAssessment>> getHistory(
            @RequestParam String scaleType,
            HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        List<PsychologicalAssessment> list = assessmentService.getHistory(userId, scaleType);
        return Result.success(list);
    }

    /**
     * GET /api/assessment/latest
     * 获取用户最近一次测评记录（不限量表）
     */
    @GetMapping("/latest")
    public Result<PsychologicalAssessment> getLatest(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        PsychologicalAssessment record = assessmentService.getLatestAssessment(userId);
        return Result.success(record);
    }

    /**
     * GET /api/assessment/result/{id}
     * 根据ID获取测评记录详情
     */
    @GetMapping("/result/{id}")
    public Result<PsychologicalAssessment> getResult(@PathVariable Long id, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        PsychologicalAssessment record = assessmentService.getAssessmentById(id);
        if (record == null || !record.getUserId().equals(userId)) {
            return Result.error("记录不存在");
        }
        return Result.success(record);
    }
}

