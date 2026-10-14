package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;
import java.util.Map;

/** 管理端测评题目新增或编辑请求。 */
@Data
public class AdminAssessmentQuestionRequest {

    @NotBlank(message = "量表类型不能为空")
    private String scaleType;

    @NotNull(message = "题号不能为空")
    private Integer questionNo;

    @NotBlank(message = "题目内容不能为空")
    @Size(max = 500, message = "题目内容不能超过500个字符")
    private String questionText;

    @NotEmpty(message = "选项不能为空")
    private List<Map<String, Object>> options;

    @Size(max = 50, message = "维度不能超过50个字符")
    private String dimension;

    private Integer status;
}