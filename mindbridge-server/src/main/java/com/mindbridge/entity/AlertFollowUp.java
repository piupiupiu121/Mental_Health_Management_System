package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 预警跟进记录实体
 * 对应表 alert_follow_up（人工跟进：跟进/回访/转介升级/结案）
 */
@Data
@TableName("alert_follow_up")
public class AlertFollowUp {

    /** 记录ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联预警ID */
    private Long alertId;

    /** 操作疏导师用户ID */
    private Long counselorId;

    /** 动作类型: FOLLOW_UP跟进 / RETURN_VISIT回访 / ESCALATION转介升级 / CLOSE结案 */
    private String actionType;

    /** 跟进内容 */
    private String followUpContent;

    /** 转介资源（机构/热线名称与联系方式） */
    private String referralResource;

    /** 下次回访提醒时间 */
    private LocalDateTime nextCallbackTime;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
