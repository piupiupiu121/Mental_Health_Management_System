-- MindBridge 风险意图影子模式升级脚本
-- 适用：MySQL 8.0+，数据库 psy_guidance

DROP PROCEDURE IF EXISTS `upgrade_risk_shadow_mode`;

DELIMITER $$

CREATE PROCEDURE `upgrade_risk_shadow_mode`()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'risk_intent_assessment'
          AND COLUMN_NAME = 'shadow_mode'
    ) THEN
        ALTER TABLE `risk_intent_assessment`
            ADD COLUMN `shadow_mode` TINYINT(1) NOT NULL DEFAULT 0
                COMMENT '是否影子模式' AFTER `decision_source`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'risk_intent_assessment'
          AND COLUMN_NAME = 'shadow_decision'
    ) THEN
        ALTER TABLE `risk_intent_assessment`
            ADD COLUMN `shadow_decision` VARCHAR(20) NULL
                COMMENT '影子模式建议动作' AFTER `shadow_mode`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'risk_intent_assessment'
          AND COLUMN_NAME = 'shadow_risk_intent'
    ) THEN
        ALTER TABLE `risk_intent_assessment`
            ADD COLUMN `shadow_risk_intent` VARCHAR(50) NULL
                COMMENT '影子模式建议风险意图' AFTER `shadow_decision`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'risk_intent_assessment'
          AND COLUMN_NAME = 'shadow_risk_level'
    ) THEN
        ALTER TABLE `risk_intent_assessment`
            ADD COLUMN `shadow_risk_level` VARCHAR(20) NULL
                COMMENT '影子模式建议风险等级' AFTER `shadow_risk_intent`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'risk_intent_assessment'
          AND COLUMN_NAME = 'shadow_risk_score'
    ) THEN
        ALTER TABLE `risk_intent_assessment`
            ADD COLUMN `shadow_risk_score` INT NULL
                COMMENT '影子模式建议风险分值' AFTER `shadow_risk_level`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'risk_intent_assessment'
          AND COLUMN_NAME = 'shadow_decision_source'
    ) THEN
        ALTER TABLE `risk_intent_assessment`
            ADD COLUMN `shadow_decision_source` VARCHAR(20) NULL
                COMMENT '影子模式建议来源' AFTER `shadow_risk_score`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'risk_intent_assessment'
          AND COLUMN_NAME = 'shadow_reason_summary'
    ) THEN
        ALTER TABLE `risk_intent_assessment`
            ADD COLUMN `shadow_reason_summary` VARCHAR(1000) NULL
                COMMENT '影子模式建议说明' AFTER `shadow_decision_source`;
    END IF;
END$$

DELIMITER ;

CALL `upgrade_risk_shadow_mode`();
DROP PROCEDURE IF EXISTS `upgrade_risk_shadow_mode`;

SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'risk_intent_assessment'
  AND COLUMN_NAME LIKE 'shadow_%';
