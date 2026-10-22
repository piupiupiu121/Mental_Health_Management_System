package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 疏导师将案例转介给其他疏导师。 */
@Data
public class CounselorTransferRequest {

    @NotNull(message = "目标疏导师不能为空")
    private Long targetCounselorId;

    @NotBlank(message = "转介原因不能为空")
    @Size(max = 500, message = "转介原因不能超过500字")
    private String reason;
}
