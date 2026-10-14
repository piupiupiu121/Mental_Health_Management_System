package com.mindbridge.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 知识库批量同步结果。 */
@Data
public class AdminKnowledgeSyncVO {
    private Integer total;
    private Integer success;
    private Integer failed;
    private List<String> errors = new ArrayList<>();
}