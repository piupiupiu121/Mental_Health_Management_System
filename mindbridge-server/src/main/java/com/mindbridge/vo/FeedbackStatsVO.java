package com.mindbridge.vo;

import lombok.Data;

/** 案例反馈工作台统计。 */
@Data
public class FeedbackStatsVO {

    private Long total;
    private Long pending;
    private Long read;
    private Long replied;
    private Long processed;
    private Double averageOverallScore;
}