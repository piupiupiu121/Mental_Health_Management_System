package com.mindbridge.vo;

import lombok.Data;

import java.util.List;

/** 管理端预警质量与疏导师纠错统计。 */
@Data
public class AlertQualityStatsVO {

    private Long totalAlerts;
    private Long totalFeedback;
    private Long confirmed;
    private Long falsePositive;

    /** 反馈覆盖率（百分比，保留一位小数）。 */
    private Double feedbackCoverage;

    /** 有效确认率（百分比，保留一位小数）。 */
    private Double confirmedRate;

    /** 误报率（百分比，保留一位小数）。 */
    private Double falsePositiveRate;

    private Long correctedIntentCount;
    private Long correctedRiskLevelCount;

    /** 影子模式评估次数。 */
    private Long shadowAssessmentCount;

    /** 影子模式建议创建预警的次数。 */
    private Long shadowAlertSuggestedCount;

    /** 影子模式建议预警的占比（百分比）。 */
    private Double shadowAlertRate;

    /** 影子建议预警、但实际未创建预警的次数。 */
    private Long shadowOnlySuggestedCount;
    private List<DistributionItem> correctedIntentDistribution;
    private List<DistributionItem> correctedRiskLevelDistribution;

    @Data
    public static class DistributionItem {
        private String key;
        private Long count;

        public DistributionItem() {
        }

        public DistributionItem(String key, Long count) {
            this.key = key;
            this.count = count;
        }
    }
}
