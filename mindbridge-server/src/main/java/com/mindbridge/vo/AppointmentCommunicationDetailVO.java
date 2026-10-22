package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** 预约沟通详情。 */
@Data
public class AppointmentCommunicationDetailVO {

    private Long appointmentId;
    private String myRole;
    private String peerName;
    private String status;
    private String topic;
    private LocalDate appointmentDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private List<AppointmentCommunicationMessageVO> messages;
}
