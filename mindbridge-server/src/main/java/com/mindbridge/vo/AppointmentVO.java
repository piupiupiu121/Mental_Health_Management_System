package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 预约记录展示对象。 */
@Data
public class AppointmentVO {

    private Long id;
    private Long userId;
    private String userName;
    private Long counselorId;
    private String counselorName;
    private String counselorAvatar;
    private LocalDate appointmentDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String consultationType;
    private String topic;
    private String contactPreference;
    private String status;
    private String userNote;
    private String counselorNote;
    private LocalDateTime createTime;
}
