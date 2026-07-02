package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 心理测评记录实体
 */
@Data
@TableName("psychological_assessment")
public class PsychologicalAssessment {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 量表类型 PHQ-9 / GAD-7 */
    private String scaleType;

    /** 总分 */
    private Integer totalScore;

    /** 每题得分明细（JSON） */
    private String scoreDetail;

    /** 测评解读 */
    private String interpretation;

    /** 风险等级：normal / mild / moderate / severe */
    private String riskLevel;

    /** 答题耗时（秒） */
    private Integer completionTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
