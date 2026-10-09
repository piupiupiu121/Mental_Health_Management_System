package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 预警案例转派日志。 */
@Data
@TableName("alert_transfer_log")
public class AlertTransferLog {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long alertId;
    private Long feedbackId;
    private Long fromCounselorId;
    private Long toCounselorId;
    private Long operatorId;
    private String reason;
    private LocalDateTime createTime;
}