package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 心理疏导师展示资料。 */
@Data
@TableName("counselor_profile")
public class CounselorProfile {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long counselorId;
    private String specialties;
    private String introduction;
    private Integer experienceYears;
    private String consultationModes;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
