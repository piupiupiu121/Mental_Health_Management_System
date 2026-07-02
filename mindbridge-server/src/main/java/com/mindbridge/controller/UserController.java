package com.mindbridge.controller;

import com.mindbridge.dto.*;
import com.mindbridge.service.UserService;
import com.mindbridge.vo.Result;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 用户控制器
 * 提供登录、注册、验证码等接口
 */
@RestController
@RequestMapping("/api/user")
public class UserController {

    @Autowired
    private UserService userService;

    /**
     * 获取图形验证码
     * GET /api/user/captcha
     * @return { code, msg, data: { uuid, image(base64) } }
     */
    @GetMapping("/captcha")
    public Result<CaptchaResponse> getCaptcha() {
        CaptchaResponse captcha = userService.generateCaptcha();
        return Result.success(captcha);
    }

    /**
     * 用户登录
     * POST /api/user/login
     * @param request 登录请求体（username, password, captchaUuid, captchaCode）
     * @return { code, msg, data: { token, role, username } }
     */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = userService.login(request);
        return Result.success(response);
    }

    /**
     * 用户注册
     * POST /api/user/register
     * @param request 注册请求体（username, password, phone, email, emailCode）
     * @return { code, msg }
     */
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest request) {
        userService.register(request);
        return Result.success();
    }

    /**
     * 发送邮箱验证码
     * POST /api/user/send-email-code
     * @param request 请求体（email）
     * @return { code, msg }
     */
    @PostMapping("/send-email-code")
    public Result<Void> sendEmailCode(@Valid @RequestBody SendEmailCodeRequest request) {
        userService.sendEmailCode(request.getEmail());
        return Result.success();
    }
}
