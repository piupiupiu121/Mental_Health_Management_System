package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 来访者端沟通会话摘要 VO
 */
@Data
public class CommunicationThreadVO {

    private Long alertId;

    /** 疏导师昵称 */
    private String counselorName;

    /** 风险等级 */
    private String riskLevel;

    /** 预警状态 */
    private String status;

    /** 最近一条消息预览 */
    private String lastMessagePreview;

    /** 最近消息时间 */
    private LocalDateTime lastTime;

    /** 未读消息数 */
    private Integer unreadCount;
}
