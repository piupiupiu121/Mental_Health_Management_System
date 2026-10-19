package com.mindbridge.vo;

import com.mindbridge.entity.EmotionCheckin;
import lombok.Data;

/** 情绪打卡提交结果，包含打卡记录与风险判断。 */
@Data
public class EmotionCheckinResultVO {

    private EmotionCheckin checkin;
    private EmotionRiskAssessmentVO assessment;
}
