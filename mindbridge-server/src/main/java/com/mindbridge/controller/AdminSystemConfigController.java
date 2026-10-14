package com.mindbridge.controller;

import com.mindbridge.service.AdminSystemConfigService;
import com.mindbridge.vo.AdminSystemConfigVO;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/system-config")
public class AdminSystemConfigController extends AdminBaseController {

    @Autowired
    private AdminSystemConfigService configService;

    @GetMapping
    public Result<List<AdminSystemConfigVO>> list() {
        return Result.success(configService.list());
    }

    @PutMapping
    public Result<Void> update(@RequestBody Map<String, String> values, HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        configService.update(values, adminId);
        recordOperation(adminId, request, "系统配置", "更新配置", "system_config", null,
                "更新配置项：" + String.join(",", values.keySet()));
        return Result.success();
    }
}