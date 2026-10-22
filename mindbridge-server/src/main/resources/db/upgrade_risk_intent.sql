-- MindBridge 风险意图识别升级脚本
-- 适用：MySQL 8.0+，数据库 psy_guidance
-- 执行后新增风险意图字段、消息级评估表和必要索引。

DROP PROCEDURE IF EXISTS `upgrade_risk_intent`;

DELIMITER $$

CREATE PROCEDURE `upgrade_risk_intent`()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND COLUMN_NAME = 'intent_code'
    ) THEN
        ALTER TABLE `alert_record`
            ADD COLUMN `intent_code` VARCHAR(50) NULL
                COMMENT '风险意图编码' AFTER `classification_source`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND COLUMN_NAME = 'intent_confidence'
    ) THEN
        ALTER TABLE `alert_record`
            ADD COLUMN `intent_confidence` DECIMAL(4,3) NULL
                COMMENT '风险意图判定置信度' AFTER `intent_code`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND COLUMN_NAME = 'intent_source'
    ) THEN
        ALTER TABLE `alert_record`
            ADD COLUMN `intent_source` VARCHAR(20) NULL
                COMMENT '风险意图来源: rule/ai/rule+ai/legacy' AFTER `intent_confidence`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND COLUMN_NAME = 'peak_message_id'
    ) THEN
        ALTER TABLE `alert_record`
            ADD COLUMN `peak_message_id` BIGINT NULL
                COMMENT '最高风险证据对应消息ID' AFTER `intent_source`;
    END IF;

    CREATE TABLE IF NOT EXISTS `risk_intent_assessment` (
        `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '评估ID',
        `user_id` BIGINT NOT NULL COMMENT '来访者用户ID',
        `session_id` BIGINT NOT NULL COMMENT '会话ID',
        `message_id` BIGINT NOT NULL COMMENT '用户消息ID',
        `dialogue_intent` VARCHAR(32) NULL COMMENT '对话意图',
        `risk_intent` VARCHAR(50) NULL COMMENT '风险意图',
        `risk_level` VARCHAR(20) NOT NULL DEFAULT 'none' COMMENT '风险等级',
        `risk_score` INT NOT NULL DEFAULT 0 COMMENT '风险分值0-100',
        `confidence` DECIMAL(4,3) NULL COMMENT '模型置信度0-1',
        `subject` VARCHAR(20) NULL COMMENT '风险主体: self/other/unknown',
        `temporality` VARCHAR(20) NULL COMMENT '时间属性',
        `assertion` VARCHAR(20) NULL COMMENT '断言属性',
        `immediacy` VARCHAR(20) NULL COMMENT '紧急程度',
        `issue_type` VARCHAR(50) NULL COMMENT '问题领域',
        `decision` VARCHAR(20) NOT NULL DEFAULT 'ignore' COMMENT 'alert/watch/ignore',
        `alert_id` BIGINT NULL COMMENT '关联预警ID',
        `evidence_redacted` VARCHAR(500) NULL COMMENT '脱敏证据片段',
        `reason_summary` VARCHAR(1000) NULL COMMENT '决策摘要',
        `decision_source` VARCHAR(20) NULL COMMENT 'rule/ai/rule+ai',
        `model_name` VARCHAR(100) NULL COMMENT '模型名称',
        `prompt_version` VARCHAR(50) NULL COMMENT 'Prompt版本',
        `latency_ms` BIGINT NULL COMMENT '分析耗时毫秒',
        `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
        PRIMARY KEY (`id`),
        KEY `idx_risk_assessment_message` (`message_id`),
        KEY `idx_risk_assessment_session_time` (`session_id`, `create_time`),
        KEY `idx_risk_assessment_alert` (`alert_id`),
        KEY `idx_risk_assessment_decision` (`decision`, `create_time`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
      COMMENT='消息级风险意图评估记录';

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND INDEX_NAME = 'idx_alert_intent'
    ) THEN
        ALTER TABLE `alert_record`
            ADD INDEX `idx_alert_intent` (`intent_code`);
    END IF;
END$$

DELIMITER ;

CALL `upgrade_risk_intent`();
DROP PROCEDURE IF EXISTS `upgrade_risk_intent`;

-- 历史预警没有意图数据，统一标记为 legacy，避免伪造具体意图。
UPDATE `alert_record`
SET `intent_code` = 'UNKNOWN',
    `intent_source` = 'legacy'
WHERE `intent_code` IS NULL OR `intent_code` = '';

SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'alert_record'
  AND COLUMN_NAME IN ('intent_code', 'intent_confidence', 'intent_source', 'peak_message_id');

SELECT TABLE_NAME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'risk_intent_assessment';
