package com.mindbridge.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 图形验证码响应 DTO
 */
@Data
@AllArgsConstructor
public class CaptchaResponse {

    /** 验证码 UUID（用于关联验证码内容） */
    private String uuid;

    /** 验证码图片 Base64 编码（不含 data:image 前缀） */
    private String image;
}
