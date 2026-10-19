package com.mindbridge.service;

import com.mindbridge.entity.EmotionCheckin;
import com.mindbridge.vo.EmotionRiskAssessmentVO;

/** 情绪打卡风险判断与预警接入服务。 */
public interface EmotionRiskAssessmentService {

    EmotionRiskAssessmentVO evaluateAndRecord(EmotionCheckin checkin, Long userId);

    EmotionRiskAssessmentVO getLatestAssessment(Long userId);
}
