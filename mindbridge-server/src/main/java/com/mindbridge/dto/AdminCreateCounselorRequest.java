package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理员新增疏导师账号。 */
@Data
public class AdminCreateCounselorRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(max = 50, message = "用户名不能超过50个字符")
    private String username;

    @NotBlank(message = "初始密码不能为空")
    @Size(min = 6, max = 64, message = "密码长度应为6-64位")
    private String password;

    @Size(max = 50, message = "昵称不能超过50个字符")
    private String nickname;

    @Size(max = 20, message = "手机号不能超过20个字符")
    private String phone;

    @Size(max = 100, message = "邮箱不能超过100个字符")
    private String email;

    @Size(max = 255, message = "擅长方向不能超过255个字符")
    private String specialties;
}
