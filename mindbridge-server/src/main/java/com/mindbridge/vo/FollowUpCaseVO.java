package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 人工跟进案例 VO（当前疏导师名下，脱敏展示来访者编号）
 */
@Data
public class FollowUpCaseVO {

    /** 预警ID */
    private Long alertId;

    /** 来访者编号（脱敏，如 U000123） */
    private String userCode;

    /** 风险等级: high / medium / low */
    private String riskLevel;

    /** 状态: processing / closed */
    private String status;

    /** 触发内容摘要 */
    private String triggerContent;

    /** 风险关键词 */
    private String riskKeywords;

    /** 预警创建时间 */
    private LocalDateTime createTime;

    /** 接警/处理时间 */
    private LocalDateTime handledAt;

    /** 结案时间 */
    private LocalDateTime closedAt;

    /** 最近一次动作类型 */
    private String lastActionType;

    /** 最近一次跟进内容 */
    private String lastFollowUpContent;

    /** 最近一次跟进时间 */
    private LocalDateTime lastFollowUpTime;

    /** 最近一次消息预览 */
    private String lastMessagePreview;

    /** 最近一次消息时间 */
    private LocalDateTime lastMessageTime;

    /** 下次回访提醒时间 */
    private LocalDateTime nextRemindAt;

    /** 是否已到回访时间（逾期待回访） */
    private Boolean remindDue;

    /** 来访者新回复未读数 */
    private Integer unreadUserMessages;
}
