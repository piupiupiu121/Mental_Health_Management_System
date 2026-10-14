package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AdminSystemConfigVO {
    private Long id;
    private String configKey;
    private String configValue;
    private String description;
    private LocalDateTime updateTime;
}