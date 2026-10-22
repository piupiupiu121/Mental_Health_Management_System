package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 脱敏会话查看详情 VO
 * 包含预警信息、关联会话或情绪打卡上下文。
 */
@Data
public class AlertSessionVO {

    /** 预警ID */
    private Long alertId;

    /** 来访者编号（脱敏展示） */
    private String userCode;

    /** 来源类型: chat / emotion_checkin */
    private String sourceType;

    /** 来源展示名称 */
    private String sourceLabel;

    /** 风险等级 */
    private String riskLevel;

    /** 风险分值 0-100 */
    private Integer riskScore;

    /** 问题领域标签 */
    private String issueType;

    /** AI 问题领域判定置信度 */
    private Double issueConfidence;

    /** 问题领域来源: ai / rule */
    private String classificationSource;

    /** 风险意图编码 */
    private String intentCode;

    /** 风险意图判定置信度 */
    private Double intentConfidence;

    /** 风险意图来源: rule / ai / rule+ai */
    private String intentSource;

    /** 状态 */
    private String status;

    /** 触发内容摘要 */
    private String triggerContent;

    /** 风险关键词 */
    private String riskKeywords;

    /** 判定依据 */
    private String judgeBasis;

    /** 接警疏导师姓名 */
    private String counselorName;

    /** 预警创建时间 */
    private LocalDateTime createTime;

    /** 疏导师质量反馈类型 */
    private String qualityFeedbackType;

    /** 疏导师质量反馈原因 */
    private String qualityFeedbackReason;

    /** 疏导师纠正后的风险意图 */
    private String qualityCorrectedIntent;

    /** 疏导师纠正后的风险等级 */
    private String qualityCorrectedRiskLevel;

    /** 情绪打卡上下文（来源为情绪打卡时存在） */
    private AlertEmotionContextVO emotionContext;

    /** 关联会话ID（无则为空） */
    private Long sessionId;

    /** 会话标题 */
    private String sessionTitle;

    /** 会话开始时间 */
    private LocalDateTime sessionStartTime;

    /** 会话消息列表（已解密、按时间正序） */
    private List<AlertMessageVO> messages;
}
