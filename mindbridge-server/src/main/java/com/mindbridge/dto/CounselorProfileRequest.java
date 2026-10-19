package com.mindbridge.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 疏导师资料更新请求。 */
@Data
public class CounselorProfileRequest {

    @Size(max = 255, message = "擅长方向不能超过255字")
    private String specialties;

    @Size(max = 1000, message = "个人简介不能超过1000字")
    private String introduction;

    @Min(value = 0, message = "从业年限不能小于0")
    @Max(value = 60, message = "从业年限不能超过60")
    private Integer experienceYears;

    @Size(max = 100, message = "咨询方式不能超过100字")
    private String consultationModes;
}
