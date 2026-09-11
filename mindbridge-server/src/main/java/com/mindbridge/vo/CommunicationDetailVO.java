package com.mindbridge.vo;

import lombok.Data;

import java.util.List;

/**
 * 在线沟通详情 VO（含对方身份与消息时间线）
 */
@Data
public class CommunicationDetailVO {

    private Long alertId;

    /** 当前用户角色: counselor / user */
    private String myRole;

    /** 对方展示名：疏导师侧为来访者编号，来访者侧为疏导师昵称 */
    private String peerName;

    /** 消息列表（按时间升序） */
    private List<CommunicationMessageVO> messages;
}
