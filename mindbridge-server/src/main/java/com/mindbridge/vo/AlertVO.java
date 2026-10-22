package com.mindbridge.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 预警列表项 VO（已脱敏，疏导师侧仅展示来访者编号）
 */
@Data
public class AlertVO {

    /** 预警ID */
    private Long id;

    /** 来访者编号（脱敏展示，如 U000123） */
    private String userCode;

    /** 来源类型: chat / emotion_checkin */
    private String sourceType;

    /** 来源展示名称 */
    private String sourceLabel;

    /** 风险等级: high / medium / low */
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

    /** 状态: pending / processing / closed / ignored */
    private String status;

    /** 触发预警的脱敏内容摘要 */
    private String triggerContent;

    /** 命中的风险关键词 */
    private String riskKeywords;

    /** 判定依据摘要 */
    private String judgeBasis;

    /** 接警疏导师姓名（未接警为空） */
    private String counselorName;

    /** 是否仍位于公共预警池 */
    private Boolean publicPool;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 接警/处理时间 */
    private LocalDateTime handledAt;
}
