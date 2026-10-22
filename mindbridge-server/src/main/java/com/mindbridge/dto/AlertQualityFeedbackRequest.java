package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 疏导师提交预警质量反馈。 */
@Data
public class AlertQualityFeedbackRequest {

    @NotBlank(message = "请选择反馈类型")
    private String feedbackType;

    /** 疏导师纠正后的风险意图。 */
    @Size(max = 50, message = "修正意图编码不能超过50字")
    private String correctedIntent;

    /** 疏导师纠正后的风险等级：high / medium / low / none。 */
    @Size(max = 20, message = "修正风险等级不能超过20字")
    private String correctedRiskLevel;

    @Size(max = 500, message = "反馈原因不能超过500字")
    private String reason;
}
