package com.mindbridge.vo;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDateTime;

/** 管理端测评题目展示对象。 */
@Data
public class AdminAssessmentQuestionVO {
    private Long id;
    private String scaleType;
    private Integer questionNo;
    private String questionText;
    private JsonNode options;
    private String dimension;
    private Integer status;
    private LocalDateTime createTime;
}