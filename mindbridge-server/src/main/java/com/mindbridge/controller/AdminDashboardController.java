package com.mindbridge.controller;

import com.mindbridge.service.AdminDashboardService;
import com.mindbridge.vo.AdminDashboardVO;
import com.mindbridge.vo.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 管理端仪表盘接口。 */
@RestController
@RequestMapping("/api/admin/dashboard")
public class AdminDashboardController {

    @Autowired
    private AdminDashboardService dashboardService;

    @GetMapping("/overview")
    public Result<AdminDashboardVO> overview(@RequestParam(defaultValue = "30") int days) {
        return Result.success(dashboardService.getOverview(days));
    }
}