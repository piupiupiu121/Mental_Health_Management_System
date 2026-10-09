package com.mindbridge.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 管理员转派案例请求。 */
@Data
public class FeedbackTransferRequest {

    @NotNull(message = "目标疏导师不能为空")
    private Long targetCounselorId;

    private String reason;
}