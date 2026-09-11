package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 完成回访记录请求（标记本次回访已执行）
 */
@Data
public class ReturnVisitRequest {

    @NotBlank(message = "回访记录内容不能为空")
    private String content;
}
