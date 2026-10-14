package com.mindbridge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 心理测评题目实体
 */
@Data
@TableName("assessment_question")
public class AssessmentQuestion {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 量表类型 PHQ-9 / GAD-7 */
    private String scaleType;

    /** 题号 */
    private Integer questionNo;

    /** 题目文本 */
    private String questionText;

    /** 选项（JSON 字符串，如 [{"text":"没有","value":0},{"text":"有","value":1}]） */
    private String options;

    /** 维度 */
    private String dimension;

    /** 状态：1启用 / 0停用 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
