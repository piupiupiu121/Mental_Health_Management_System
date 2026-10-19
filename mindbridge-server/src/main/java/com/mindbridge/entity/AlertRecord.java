package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 预警记录实体类
 * 对应表 alert_record，统一承载聊天、情绪打卡等风险预警。
 */
@Data
@TableName("alert_record")
public class AlertRecord {

    /** 预警ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 触发预警的来访者用户ID */
    private Long userId;

    /** 触发预警的对话会话ID */
    private Long sessionId;

    /** 触发预警的对话消息ID */
    private Long messageId;

    /** 来源类型: chat / emotion_checkin / assessment */
    private String sourceType;

    /** 来源记录ID */
    private Long sourceId;

    /** 风险等级: high / medium / low */
    private String riskLevel;

    /** 风险分值 0-100 */
    private Integer riskScore;

    /** 状态: pending待处理 / processing处理中 / closed已结案 / ignored已忽略 */
    private String status;

    /** 触发预警的脱敏内容摘要 */
    private String triggerContent;

    /** 命中的风险关键词（逗号分隔） */
    private String riskKeywords;

    /** 风险判定依据摘要 */
    private String judgeBasis;

    /** 接警疏导师用户ID */
    private Long assignedCounselorId;

    /** 接警/处理时间 */
    private LocalDateTime handledAt;

    /** 结案时间 */
    private LocalDateTime closedAt;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
