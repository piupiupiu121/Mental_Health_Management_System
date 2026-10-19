package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 预约相关站内通知。 */
@Data
@TableName("appointment_notification")
public class AppointmentNotification {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long recipientId;
    private Long appointmentId;
    private String type;
    private String title;
    private String content;
    private Boolean isRead;
    private LocalDateTime createTime;
}
