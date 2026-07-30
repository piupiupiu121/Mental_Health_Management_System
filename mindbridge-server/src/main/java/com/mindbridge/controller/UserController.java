package com.mindbridge.controller;

import com.mindbridge.dto.*;
import com.mindbridge.entity.User;
import com.mindbridge.service.UserService;
import com.mindbridge.vo.Result;
import com.mindbridge.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/user")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private JwtUtil jwtUtil;

    private Long getCurrentUserId(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return jwtUtil.getUserIdFromToken(bearerToken.substring(7));
        }
        throw new RuntimeException("未登录");
    }

    @GetMapping("/captcha")
    public Result<CaptchaResponse> getCaptcha() {
        CaptchaResponse captcha = userService.generateCaptcha();
        return Result.success(captcha);
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = userService.login(request);
        return Result.success(response);
    }

    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest request) {
        userService.register(request);
        return Result.success();
    }

    @PostMapping("/send-email-code")
    public Result<Void> sendEmailCode(@Valid @RequestBody SendEmailCodeRequest request) {
        userService.sendEmailCode(request.getEmail());
        return Result.success();
    }

    @GetMapping("/profile")
    public Result<User> getProfile(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        return Result.success(userService.getUserProfile(userId));
    }

    @PutMapping("/profile")
    public Result<Void> updateProfile(@RequestBody Map<String, String> body, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        String nickname = body.getOrDefault("nickname", "");
        String email = body.getOrDefault("email", "");
        userService.updateProfile(userId, nickname, email);
        return Result.success();
    }

    @PostMapping("/profile/avatar")
    public Result<String> uploadAvatar(@RequestParam("avatarFile") MultipartFile file, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        if (file.isEmpty()) {
            return Result.error("上传文件为空");
        }
        String avatarUrl = userService.saveAvatar(userId, file);
        return Result.success(avatarUrl);
    }

    @PutMapping("/change-password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest changeRequest, HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        userService.changePassword(userId, changeRequest.getOldPassword(), changeRequest.getNewPassword());
        return Result.success();
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> getUserStats(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        return Result.success(userService.getUserStats(userId));
    }

    @GetMapping("/export-data")
    public Result<Map<String, Object>> exportUserData(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        return Result.success(userService.exportUserData(userId));
    }

    @PutMapping("/deactivate")
    public Result<Void> deactivateAccount(HttpServletRequest request) {
        Long userId = getCurrentUserId(request);
        userService.deactivateAccount(userId);
        return Result.success();
    }
}
