package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 情绪打卡风险判断记录。 */
@Data
@TableName("emotion_risk_evaluation")
public class EmotionRiskEvaluation {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long checkinId;
    private Long userId;
    private String riskLevel;
    private Integer riskScore;
    private String riskReasons;
    private String riskKeywords;
    private Integer windowDays;
    private LocalDateTime createTime;
}
