package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalTime;

/** 心理疏导师每周固定排班。 */
@Data
@TableName("counselor_schedule")
public class CounselorSchedule {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long counselorId;
    private Integer weekday;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer enabled;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
