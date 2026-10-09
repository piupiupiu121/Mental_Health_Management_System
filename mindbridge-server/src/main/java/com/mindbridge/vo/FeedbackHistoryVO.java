package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 反馈评分历史版本。 */
@Data
public class FeedbackHistoryVO {

    private Long id;
    private Integer version;
    private Integer overallScore;
    private Integer responseSpeedScore;
    private Integer professionalismScore;
    private Integer communicationScore;
    private Integer helpfulnessScore;
    private String comment;
    private String changeType;
    private LocalDateTime createTime;
    private List<FeedbackAttachmentVO> attachments;
}