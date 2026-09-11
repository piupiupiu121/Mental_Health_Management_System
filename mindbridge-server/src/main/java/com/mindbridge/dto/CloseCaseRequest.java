package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 结案请求
 */
@Data
public class CloseCaseRequest {

    /** 结案记录 */
    @NotBlank(message = "结案记录不能为空")
    private String content;
}
