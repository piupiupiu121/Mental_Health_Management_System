package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 在线沟通消息 VO（内容已解密返回）
 */
@Data
public class CommunicationMessageVO {

    private Long id;

    private Long alertId;

    /** 发送方: counselor / user / system */
    private String senderType;

    /** 消息明文 */
    private String content;

    /** 是否为当前登录用户发出（前端左右气泡判断） */
    private Boolean mine;

    /** 接收方是否已读 */
    private Integer isRead;

    /** 发送时间 */
    private LocalDateTime createTime;
}
