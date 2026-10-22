package com.mindbridge.vo;

import lombok.Data;

import java.util.List;

/** 管理端影子模式评估汇总。 */
@Data
public class ShadowEvaluationVO {
    private Long totalAssessments;
    private Long shadowAlertSuggested;
    private Long shadowOnlySuggested;
    private Double shadowAlertRate;
    private Long correctedSamples;
    private Long intentMatchedCount;
    private Long riskLevelCorrectedSamples;
    private Long riskLevelMatchedCount;
    private Double intentMatchRate;
    private Double riskLevelMatchRate;
    private List<ModelBreakdown> modelBreakdown;
    private List<IntentBreakdown> intentBreakdown;
    private PageResult<ShadowAssessmentVO> page;

    @Data
    public static class ModelBreakdown {
        private String modelName;
        private String promptVersion;
        private Long total;
        private Long shadowAlertSuggested;
        private Long shadowOnlySuggested;
        private Long correctedSamples;
        private Long intentMatchedCount;
        private Double intentMatchRate;
    }

    @Data
    public static class IntentBreakdown {
        private String riskIntent;
        private Long total;
        private Long shadowAlertSuggested;
        private Long shadowOnlySuggested;
        private Long correctedSamples;
        private Long intentMatchedCount;
        private Double intentMatchRate;
    }
}
