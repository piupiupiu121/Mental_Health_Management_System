package com.mindbridge.controller;

import com.mindbridge.service.TrendService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("/api/trends")
public class TrendController {

    @Autowired
    private TrendService trendService;

    @Autowired
    private JwtUtil jwtUtil;

    private Long getCurrentUserId(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return jwtUtil.getUserIdFromToken(bearerToken.substring(7));
        }
        throw new RuntimeException("未登录");
    }

    /**
     * GET /api/trends/timeline?days=30&type=all
     * 获取统一时间轴数据，按时间排序返回
     */
    @GetMapping("/timeline")
    public Result<List<Map<String, Object>>> getTimeline(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "all") String type,
            HttpServletRequest request) {

        Long userId = getCurrentUserId(request);

        if (!"all".equals(type) && !"emotion".equals(type)
                && !"assessment".equals(type) && !"chat".equals(type)) {
            return Result.error("无效的参数类型，可选值：all/emotion/assessment/chat");
        }
        if (days < 1 || days > 365) {
            return Result.error("days参数范围1-365");
        }

        List<Map<String, Object>> data = trendService.getTimeline(userId, days, type);
        return Result.success(data);
    }

    /**
     * GET /api/trends/stats?days=30
     * 获取统计数据（打卡/测评/对话次数 + 平均情绪强度）     */
   @GetMapping("/stats")
   public Result<Map<String, Object>> getStats(
           @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "all") String type,
           HttpServletRequest request) {
       Long userId = getCurrentUserId(request);
       if (days < 1 || days > 365) {
           return Result.error("days参数范围1-365");
       }
        if (!"all".equals(type) && !"emotion".equals(type)
                && !"assessment".equals(type) && !"chat".equals(type)) {
            return Result.error("无效的参数类型，可选值：all/emotion/assessment/chat");
        }
        return Result.success(trendService.getStats(userId, days, type));
    }

    /**
     * GET /api/trends/emotion-trend?days=30
     * 获取情绪趋势（近days天按日期聚合平均强度）     */
    @GetMapping("/emotion-trend")
    public Result<List<Map<String, Object>>> getEmotionTrend(
            @RequestParam(defaultValue = "30") int days,
            HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (days < 1 || days > 365) {
            return Result.error("days参数范围1-365");
        }
        return Result.success(trendService.getEmotionTrend(userId, days));
    }

    /**
     * GET /api/trends/emotion-tags?days=30
     * 获取标签统计（词频降序）
     */
    @GetMapping("/emotion-tags")
    public Result<List<Map<String, Object>>> getEmotionTags(
            @RequestParam(defaultValue = "30") int days,
            HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (days < 1 || days > 365) {
            return Result.error("days参数范围1-365");
        }
        return Result.success(trendService.getEmotionTags(userId, days));
    }

    /**
     * GET /api/trends/daily-mood?days=30
     * 获取每日平均情绪强度，按日期升序返回
     */
    @GetMapping("/daily-mood")
    public Result<List<Map<String, Object>>> getDailyMood(
            @RequestParam(defaultValue = "30") int days,
            HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (days < 1 || days > 365) {
            return Result.error("days参数范围1-365");
        }
        return Result.success(trendService.getDailyMood(userId, days));
    }

    /**
     * GET /api/trends/daily-chats?days=30
     * 获取每日AI对话次数，按日期升序返回
     */
    @GetMapping("/daily-chats")
    public Result<List<Map<String, Object>>> getDailyChats(
            @RequestParam(defaultValue = "30") int days,
            HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (days < 1 || days > 365) {
            return Result.error("days参数范围1-365");
        }
        return Result.success(trendService.getDailyChats(userId, days));
    }

    /**
     * GET /api/trends/monthly-emotion-compare
     * 获取本月与上月各情绪类型的打卡次数对比
     */
    @GetMapping("/monthly-emotion-compare")
    public Result<Map<String, List<Map<String, Object>>>> getMonthlyEmotionCompare(
            HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        return Result.success(trendService.getMonthlyEmotionCompare(userId));
    }

}
