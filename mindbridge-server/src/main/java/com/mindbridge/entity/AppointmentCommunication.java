package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 预约在线沟通消息。 */
@Data
@TableName("appointment_communication")
public class AppointmentCommunication {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long appointmentId;
    private Long userId;
    private Long counselorId;
    private String senderType;
    private String content;
    private Integer isRead;
    private LocalDateTime readAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
