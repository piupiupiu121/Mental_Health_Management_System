package com.mindbridge.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理员指派或转派预警。 */
@Data
public class AdminAssignAlertRequest {

    @NotNull(message = "目标疏导师不能为空")
    private Long counselorId;

    @Size(max = 500, message = "转派原因不能超过500个字符")
    private String reason;
}