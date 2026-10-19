package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDate;

/** 最近情绪趋势点，供疏导师查看打卡上下文。 */
@Data
public class EmotionTrendPointVO {

    private LocalDate date;
    private String emotionType;
    private Integer intensity;
}
