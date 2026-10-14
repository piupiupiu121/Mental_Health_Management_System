package com.mindbridge.controller;

import com.mindbridge.service.AdminOperationLogService;
import com.mindbridge.vo.AdminOperationLogVO;
import com.mindbridge.vo.PageResult;
import com.mindbridge.vo.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** 管理端操作日志接口。 */
@RestController
@RequestMapping("/api/admin/logs")
public class AdminOperationLogController {

    @Autowired
    private AdminOperationLogService logService;

    @GetMapping
    public Result<PageResult<AdminOperationLogVO>> list(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Long adminId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(logService.list(module, action, adminId,
                parseDate(startDate), parseDate(endDate), page, size));
    }

    private LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new IllegalArgumentException("日期格式应为 yyyy-MM-dd");
        }
    }
}