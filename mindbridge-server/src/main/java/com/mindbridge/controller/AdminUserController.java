package com.mindbridge.controller;

import com.mindbridge.dto.AdminUpdateUserRequest;
import com.mindbridge.dto.AdminUserStatusRequest;
import com.mindbridge.service.AdminUserService;
import com.mindbridge.vo.AdminUserDetailVO;
import com.mindbridge.vo.AdminUserVO;
import com.mindbridge.vo.PageResult;
import com.mindbridge.vo.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 管理端来访者/通用账号管理。 */
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController extends AdminBaseController {

    @Autowired
    private AdminUserService adminUserService;

    @GetMapping
    public Result<PageResult<AdminUserVO>> list(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(adminUserService.listUsers(role, status, keyword, page, size));
    }

    @GetMapping("/{id}")
    public Result<AdminUserDetailVO> detail(@PathVariable Long id) {
        return Result.success(adminUserService.getUserDetail(id));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody AdminUpdateUserRequest body,
                               HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        adminUserService.updateProfile(id, body);
        recordOperation(adminId, request, "账号管理", "更新资料", "user", id,
                "更新账号 " + id + " 的基础资料");
        return Result.success();
    }

    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @Valid @RequestBody AdminUserStatusRequest body,
                                     HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        adminUserService.updateStatus(id, body.getStatus(), adminId);
        recordOperation(adminId, request, "账号管理", body.getStatus() == 1 ? "启用账号" : "禁用账号",
                "user", id, (body.getStatus() == 1 ? "启用" : "禁用") + "账号 " + id);
        return Result.success();
    }

    @PostMapping("/{id}/reset-password")
    public Result<Map<String, String>> resetPassword(@PathVariable Long id, HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        String password = adminUserService.resetPassword(id);
        recordOperation(adminId, request, "账号管理", "重置密码", "user", id,
                "重置账号 " + id + " 的登录密码");
        return Result.success(Map.of("password", password));
    }
}