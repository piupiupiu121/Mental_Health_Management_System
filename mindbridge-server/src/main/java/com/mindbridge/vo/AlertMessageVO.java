package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 脱敏会话消息 VO（内容解密后已脱敏）
 */
@Data
public class AlertMessageVO {

    /** 消息ID */
    private Long id;

    /** 消息角色: user / assistant */
    private String role;

    /** 消息内容（解密并脱敏后的文本） */
    private String content;

    /** 是否触发预警的消息 */
    private Boolean isAlertTrigger;

    /** 消息创建时间 */
    private LocalDateTime createTime;
}
