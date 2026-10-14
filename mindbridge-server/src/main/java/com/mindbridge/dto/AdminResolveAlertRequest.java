package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理员结案或忽略预警。 */
@Data
public class AdminResolveAlertRequest {

    @NotBlank(message = "处理原因不能为空")
    @Size(max = 500, message = "处理原因不能超过500个字符")
    private String reason;
}