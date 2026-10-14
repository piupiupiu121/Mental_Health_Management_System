package com.mindbridge.controller;

import com.mindbridge.service.AdminDashboardService;
import com.mindbridge.service.AdminReportService;
import com.mindbridge.vo.AdminDashboardVO;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/admin/reports")
public class AdminReportController extends AdminBaseController {

    @Autowired
    private AdminReportService reportService;

    @Autowired
    private AdminDashboardService dashboardService;

    @GetMapping("/summary")
    public Result<AdminDashboardVO> summary(@RequestParam(defaultValue = "30") int days) {
        return Result.success(dashboardService.getOverview(days));
    }

    @GetMapping("/export/{type}")
    public ResponseEntity<byte[]> export(@PathVariable String type,
                                         @RequestParam(defaultValue = "30") int days,
                                         HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        byte[] data = reportService.export(type, days);
        recordOperation(adminId, request, "运营报表", "导出报表", "report", null, "导出 " + type + " 报表，范围 " + days + " 天");
        String filename = URLEncoder.encode(type + "-report-" + days + "d.csv", StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + filename)
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(data);
    }
}