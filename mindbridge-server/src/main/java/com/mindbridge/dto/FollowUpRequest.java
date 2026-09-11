package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 填写跟进记录请求
 * remindAt 可选：勾选“安排回访”时传入下次回访提醒时间
 */
@Data
public class FollowUpRequest {

    @NotBlank(message = "跟进内容不能为空")
    private String content;

    /** 下次回访提醒时间（可选） */
    private LocalDateTime remindAt;
}
