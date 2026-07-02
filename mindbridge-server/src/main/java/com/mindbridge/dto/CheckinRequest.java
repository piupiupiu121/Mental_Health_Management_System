package com.mindbridge.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 情绪打卡请求 DTO
 */
@Data
public class CheckinRequest {

    /** 情绪类型 (happy/calm/sad/anxious/angry/tired) */
    @NotBlank(message = "情绪类型不能为空")
    private String emotionType;

    /** 情绪强度 (1-5) */
    @NotNull(message = "情绪强度不能为空")
    @Min(value = 1, message = "强度最小为1")
    @Max(value = 5, message = "强度最大为5")
    private Integer intensity;

    /** 情绪标签（逗号分隔，如 "学业压力,人际关系"） */
    private String tags;

    /** 日记文本 */
    private String diaryText;

    /** 图片URL（可选） */
    private String diaryImage;
}