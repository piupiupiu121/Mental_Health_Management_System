package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 来访者预约心理疏导师记录。 */
@Data
@TableName("counselor_appointment")
public class CounselorAppointment {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long userId;
    private Long counselorId;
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
    private LocalDateTime updateTime;
}
