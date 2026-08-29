package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 脱敏会话查看详情 VO
 * 包含预警信息 + 关联会话消息时间线（已脱敏、已解密）
 */
@Data
public class AlertSessionVO {

    /** 预警ID */
    private Long alertId;

    /** 来访者编号（脱敏展示） */
    private String userCode;

    /** 风险等级 */
    private String riskLevel;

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

    /** 关联会话ID（无则为空） */
    private Long sessionId;

    /** 会话标题 */
    private String sessionTitle;

    /** 会话开始时间 */
    private LocalDateTime sessionStartTime;

    /** 会话消息列表（已解密、按时间正序） */
    private List<AlertMessageVO> messages;
}
