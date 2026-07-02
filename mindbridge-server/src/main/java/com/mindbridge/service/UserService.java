package com.mindbridge.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.mindbridge.dto.*;
import com.mindbridge.entity.User;

/**
 * 用户服务接口
 */
public interface UserService extends IService<User> {

    /**
     * 生成图形验证码
     * @return 包含 uuid 和 base64 图片的响应对象
     */
    CaptchaResponse generateCaptcha();

    /**
     * 用户登录
     * @param request 登录请求（含用户名、密码、验证码）
     * @return 登录成功响应（含 token、角色、用户名）
     */
    LoginResponse login(LoginRequest request);

    /**
     * 用户注册
     * @param request 注册请求（含用户名、密码、手机号、邮箱、邮箱验证码）
     */
    void register(RegisterRequest request);

    /**
     * 发送邮箱验证码
     * @param email 目标邮箱地址
     */
    void sendEmailCode(String email);
}
