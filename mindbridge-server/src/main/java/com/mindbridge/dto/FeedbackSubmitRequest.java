package com.mindbridge.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 用户提交或更新案例反馈。 */
@Data
public class FeedbackSubmitRequest {

    @NotNull(message = "总体评分不能为空")
    @Min(value = 1, message = "总体评分不能低于1星")
    @Max(value = 5, message = "总体评分不能高于5星")
    private Integer overallScore;

    @NotNull(message = "响应速度评分不能为空")
    @Min(value = 1, message = "响应速度评分不能低于1星")
    @Max(value = 5, message = "响应速度评分不能高于5星")
    private Integer responseSpeedScore;

    @NotNull(message = "专业程度评分不能为空")
    @Min(value = 1, message = "专业程度评分不能低于1星")
    @Max(value = 5, message = "专业程度评分不能高于5星")
    private Integer professionalismScore;

    @NotNull(message = "沟通体验评分不能为空")
    @Min(value = 1, message = "沟通体验评分不能低于1星")
    @Max(value = 5, message = "沟通体验评分不能高于5星")
    private Integer communicationScore;

    @NotNull(message = "实际帮助程度评分不能为空")
    @Min(value = 1, message = "实际帮助程度评分不能低于1星")
    @Max(value = 5, message = "实际帮助程度评分不能高于5星")
    private Integer helpfulnessScore;

    private String comment;
}