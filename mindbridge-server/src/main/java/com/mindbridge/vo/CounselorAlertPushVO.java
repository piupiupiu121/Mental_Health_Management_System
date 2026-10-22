package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 实时推送给疏导师的新预警摘要。 */
@Data
public class CounselorAlertPushVO {

    private Long alertId;
    private String userCode;
    private String sourceType;
    private String sourceLabel;
    private String riskLevel;
    private Integer riskScore;
    private String issueType;
    private String intentCode;
    private String intentSource;
    private String triggerContent;
    private LocalDateTime createTime;
}
