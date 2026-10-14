package com.mindbridge.controller;

import com.mindbridge.service.WorkStatisticsService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.Result;
import com.mindbridge.vo.WorkStatisticsVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 疏导师个人工作统计接口。 */
@RestController
@RequestMapping("/api/work-statistics")
public class WorkStatisticsController {

    @Autowired
    private WorkStatisticsService workStatisticsService;

    @Autowired
    private JwtUtil jwtUtil;

    /** GET /api/work-statistics?days=30 */
    @GetMapping
    public Result<WorkStatisticsVO> overview(@RequestParam(defaultValue = "30") int days,
                                             HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (!StringUtils.hasText(bearerToken) || !bearerToken.startsWith("Bearer ")) {
            throw new IllegalArgumentException("未登录");
        }
        String token = bearerToken.substring(7);
        return Result.success(workStatisticsService.getStatistics(
                jwtUtil.getUserIdFromToken(token), jwtUtil.getRoleFromToken(token), days));
    }
}