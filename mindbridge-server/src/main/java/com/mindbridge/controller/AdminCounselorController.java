package com.mindbridge.controller;

import com.mindbridge.dto.AdminCreateCounselorRequest;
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

/** 管理端疏导师账号管理。 */
@RestController
@RequestMapping("/api/admin/counselors")
public class AdminCounselorController extends AdminBaseController {

    @Autowired
    private AdminUserService adminUserService;

    @GetMapping
    public Result<PageResult<AdminUserVO>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(adminUserService.listCounselors(keyword, status, page, size));
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody AdminCreateCounselorRequest body,
                               HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        Long counselorId = adminUserService.createCounselor(body);
        recordOperation(adminId, request, "疏导师管理", "新增疏导师", "user", counselorId,
                "新增疏导师账号 " + body.getUsername());
        return Result.success(counselorId);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody AdminUpdateUserRequest body,
                               HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        requireCounselor(id);
        adminUserService.updateProfile(id, body);
        recordOperation(adminId, request, "疏导师管理", "更新资料", "user", id,
                "更新疏导师 " + id + " 的基础资料");
        return Result.success();
    }

    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id,
                                     @Valid @RequestBody AdminUserStatusRequest body,
                                     HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        requireCounselor(id);
        adminUserService.updateStatus(id, body.getStatus(), adminId);
        recordOperation(adminId, request, "疏导师管理", body.getStatus() == 1 ? "启用疏导师" : "禁用疏导师",
                "user", id, (body.getStatus() == 1 ? "启用" : "禁用") + "疏导师账号 " + id);
        return Result.success();
    }

    @PostMapping("/{id}/reset-password")
    public Result<Map<String, String>> resetPassword(@PathVariable Long id, HttpServletRequest request) {
        Long adminId = currentAdminId(request);
        requireCounselor(id);
        String password = adminUserService.resetPassword(id);
        recordOperation(adminId, request, "疏导师管理", "重置密码", "user", id,
                "重置疏导师 " + id + " 的登录密码");
        return Result.success(Map.of("password", password));
    }
    private void requireCounselor(Long id) {
        AdminUserDetailVO detail = adminUserService.getUserDetail(id);
        if (!"counselor".equals(detail.getRole())) {
            throw new IllegalArgumentException("该账号不是疏导师");
        }
    }
}