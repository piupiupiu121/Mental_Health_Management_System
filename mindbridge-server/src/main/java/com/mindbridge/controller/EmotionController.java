package com.mindbridge.controller;

import com.mindbridge.dto.CheckinRequest;
import com.mindbridge.entity.EmotionCheckin;
import com.mindbridge.service.EmotionCheckinService;
import com.mindbridge.service.EmotionRiskAssessmentService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.EmotionCheckinResultVO;
import com.mindbridge.vo.EmotionRiskAssessmentVO;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 情绪数据控制器
 * 提供情绪打卡、趋势查询、标签统计接口
 */
@RestController
@RequestMapping("/api/emotion")
public class EmotionController {

    @Autowired
    private EmotionCheckinService emotionCheckinService;

    @Autowired
    private EmotionRiskAssessmentService emotionRiskAssessmentService;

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
     * POST /api/emotion/checkin
     * 提交情绪打卡
     */
    @PostMapping("/checkin")
    public Result<EmotionCheckinResultVO> checkin(@Valid @RequestBody CheckinRequest req, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);

        EmotionCheckin checkin = new EmotionCheckin();
        checkin.setEmotionType(req.getEmotionType());
        checkin.setIntensity(req.getIntensity());
        checkin.setTags(req.getTags());
        checkin.setDiaryText(req.getDiaryText());
        checkin.setDiaryImage(req.getDiaryImage());

        EmotionCheckin saved = emotionCheckinService.addCheckin(checkin, userId);
        EmotionCheckinResultVO result = new EmotionCheckinResultVO();
        result.setCheckin(saved);
        result.setAssessment(emotionRiskAssessmentService.evaluateAndRecord(saved, userId));
        return Result.success(result);
    }

    /**
     * GET /api/emotion/today
     * 查询当前用户今天的打卡记录
     */
    /**
     * GET /api/emotion/risk/latest
     * 获取当前用户最近一次情绪风险判断。
     */
    @GetMapping("/risk/latest")
    public Result<EmotionRiskAssessmentVO> getLatestRisk(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        return Result.success(emotionRiskAssessmentService.getLatestAssessment(userId));
    }
    @GetMapping("/today")
    public Result<EmotionCheckin> getTodayCheckin(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        EmotionCheckin record = emotionCheckinService.getTodayCheckin(userId);
        return Result.success(record);
    }

    /**
     * GET /api/emotion/trend?days=7
     * 获取当前用户最近 N 天的情绪趋势
     */
    @GetMapping("/trend")
    public Result<List<Map<String, Object>>> getTrend(
            @RequestParam(defaultValue = "7") int days,
            HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        return Result.success(emotionCheckinService.getTrend(userId, days));
    }

    /**
     * GET /api/emotion/tags?days=7
     * 获取当前用户最近 N 天的情绪标签统计
     */
    @GetMapping("/tags")
    public Result<List<Map<String, Object>>> getTags(
            @RequestParam(defaultValue = "7") int days,
            HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        return Result.success(emotionCheckinService.getTags(userId, days));
    }
}
