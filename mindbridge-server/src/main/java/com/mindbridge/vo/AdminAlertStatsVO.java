package com.mindbridge.vo;

import lombok.Data;

/** 管理端预警统计。 */
@Data
public class AdminAlertStatsVO {
    private Long total;
    private Long pending;
    private Long processing;
    private Long closed;
    private Long ignored;
    private Long highRiskPending;
}