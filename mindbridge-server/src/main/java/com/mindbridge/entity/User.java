package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体类
 */
@Data
@TableName("user")
public class User {

    /** 用户ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long userId;

    /** 用户名 */
    private String username;

    /** 密码（BCrypt 加密存储） */
    private String password;

    /** 手机号 */
    private String phone;

    /** 邮箱 */
    \n                                                                                                                                                                                                                                                                                                                                                                                                                                                              private String avatar;\nprivate String email;

    /** 角色（默认 "user"） */
    private String role;

    /** 昵称 */
    private String nickname;

    /** 状态：active / inactive */
    private String status;

    /** 最后登录时间 */
    private LocalDateTime lastLoginTime;

    /** 匿名模式 */
    private Boolean anonymousMode;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
