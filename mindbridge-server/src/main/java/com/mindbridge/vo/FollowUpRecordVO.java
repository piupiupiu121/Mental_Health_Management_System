package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 跟进记录 VO
 */
@Data
public class FollowUpRecordVO {

    private Long id;

    private Long alertId;

    /** 操作疏导师姓名 */
    private String counselorName;

    /** 动作类型: FOLLOW_UP / RETURN_VISIT / ESCALATION / CLOSE */
    private String actionType;

    /** 跟进内容 */
    private String content;

    /** 转介资源 */
    private String referralResource;

    /** 下次回访提醒时间 */
    private LocalDateTime nextCallbackTime;

    /** 记录时间 */
    private LocalDateTime createTime;
}
