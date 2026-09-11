package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 预警在线沟通消息实体
 * 对应表 alert_communication（疏导师与来访者针对某条预警的实时沟通，内容 AES 加密存储）
 */
@Data
@TableName("alert_communication")
public class AlertCommunication {

    /** 消息ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联预警ID */
    private Long alertId;

    /** 来访者用户ID */
    private Long userId;

    /** 疏导师用户ID */
    private Long counselorId;

    /** 发送方: counselor疏导师 / user来访者 / system系统 */
    private String senderType;

    /** 消息内容（AES 加密存储） */
    private String content;

    /** 接收方是否已读: 0未读 / 1已读 */
    private Integer isRead;

    /** 已读时间 */
    private LocalDateTime readAt;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
