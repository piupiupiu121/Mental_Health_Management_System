package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 情绪打卡预警上下文。 */
@Data
public class AlertEmotionContextVO {

    private Long checkinId;
    private LocalDate checkinDate;
    private String emotionType;
    private Integer intensity;
    private String tags;
    private String diaryText;
    private Integer riskScore;
    private List<String> riskReasons;
    private LocalDateTime checkinTime;
    private List<EmotionTrendPointVO> trend;
}
