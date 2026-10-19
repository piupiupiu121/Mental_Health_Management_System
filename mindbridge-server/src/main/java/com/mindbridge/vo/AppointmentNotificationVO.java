package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 预约站内通知。 */
@Data
public class AppointmentNotificationVO {

    private Long id;
    private Long appointmentId;
    private String type;
    private String title;
    private String content;
    private Boolean isRead;
    private LocalDateTime createTime;
}
