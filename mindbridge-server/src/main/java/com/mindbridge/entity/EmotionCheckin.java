package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 情绪打卡实体类
 */
@Data
@TableName("emotion_checkin")
public class EmotionCheckin {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 情绪类型 (happy/sad/anxious/calm 等) */
    private String emotionType;

    /** 情绪强度 (1-5) */
    private Integer intensity;

    /** 情绪标签 (逗号分隔，如 "学业压力,未来迷茫") */
    private String tags;

    /** 日记内容 */
    private String diaryText;

    /** 日记图片URL */
    private String diaryImage;

    /** 打卡日期 */
    private LocalDate checkinDate;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
