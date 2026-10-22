package com.mindbridge.vo;

import lombok.Data;

import java.util.Map;

/** 转发给通话对端的 WebRTC 信令。 */
@Data
public class AppointmentCallSignalVO {

    private Long appointmentId;
    private String type;
    private Long fromUserId;
    private String fromRole;
    private String fromName;
    private String consultationType;
    private String topic;
    private Map<String, Object> payload;
}
