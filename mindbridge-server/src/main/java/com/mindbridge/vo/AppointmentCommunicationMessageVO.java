package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 预约沟通消息。 */
@Data
public class AppointmentCommunicationMessageVO {

    private Long id;
    private Long appointmentId;
    private String senderType;
    private String content;
    private Boolean mine;
    private Integer isRead;
    private LocalDateTime createTime;
}
