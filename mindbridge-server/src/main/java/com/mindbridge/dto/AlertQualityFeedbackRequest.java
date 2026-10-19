package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 疏导师提交预警质量反馈。 */
@Data
public class AlertQualityFeedbackRequest {

    @NotBlank(message = "请选择反馈类型")
    private String feedbackType;

    @Size(max = 500, message = "反馈原因不能超过500字")
    private String reason;
}
