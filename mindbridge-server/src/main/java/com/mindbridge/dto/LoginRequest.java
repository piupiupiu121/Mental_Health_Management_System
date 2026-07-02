package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 登录请求 DTO
 */
@Data
public class LoginRequest {

    /** 用户名 */
    @NotBlank(message = "账号不能为空")
    private String username;

    /** 密码 */
    @NotBlank(message = "密码不能为空")
    private String password;

    /** 图形验证码 UUID */
    @NotBlank(message = "验证码标识不能为空")
    private String captchaUuid;

    /** 图形验证码内容 */
    @NotBlank(message = "验证码不能为空")
    private String captchaCode;
}
