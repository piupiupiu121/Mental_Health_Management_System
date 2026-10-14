package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理端知识库新增或编辑请求。 */
@Data
public class AdminKnowledgeRequest {

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题不能超过200个字符")
    private String title;

    @NotBlank(message = "内容不能为空")
    private String content;

    @Size(max = 50, message = "分类不能超过50个字符")
    private String category;

    @Size(max = 255, message = "标签不能超过255个字符")
    private String tags;

    @Size(max = 100, message = "来源不能超过100个字符")
    private String source;

    private String status;
}