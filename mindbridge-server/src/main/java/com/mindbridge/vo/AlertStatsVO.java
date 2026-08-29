package com.mindbridge.vo;

import lombok.Data;

/**
 * 预警工作台统计卡片数据
 */
@Data
public class AlertStatsVO {

    /** 待处理预警数 */
    private long pending;

    /** 高风险预警数（待处理 + 处理中） */
    private long highRisk;

    /** 今日新增预警数 */
    private long todayNew;

    /** 已结案预警数 */
    private long closed;

    /** 处理中预警数 */
    private long processing;
}
