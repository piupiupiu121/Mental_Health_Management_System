package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 转介升级请求
 */
@Data
public class EscalateRequest {

    /** 转介类型: HOSPITAL专业医院 / HOTLINE危机热线 */
    @NotBlank(message = "转介类型不能为空")
    private String escalationType;

    /** 转介资源（机构/热线名称、联系方式等） */
    @NotBlank(message = "转介资源不能为空")
    private String resource;

    /** 转介原因 */
    @NotBlank(message = "转介原因不能为空")
    private String reason;
}
