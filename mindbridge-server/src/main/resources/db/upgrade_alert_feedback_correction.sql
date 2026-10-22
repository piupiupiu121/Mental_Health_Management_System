-- MindBridge 预警质量反馈纠错字段升级脚本
-- 适用：MySQL 8.0+，数据库 psy_guidance

DROP PROCEDURE IF EXISTS `upgrade_alert_feedback_correction`;

DELIMITER $$

CREATE PROCEDURE `upgrade_alert_feedback_correction`()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_quality_feedback'
          AND COLUMN_NAME = 'corrected_intent'
    ) THEN
        ALTER TABLE `alert_quality_feedback`
            ADD COLUMN `corrected_intent` VARCHAR(50) NULL
                COMMENT '疏导师纠正后的风险意图' AFTER `feedback_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_quality_feedback'
          AND COLUMN_NAME = 'corrected_risk_level'
    ) THEN
        ALTER TABLE `alert_quality_feedback`
            ADD COLUMN `corrected_risk_level` VARCHAR(20) NULL
                COMMENT '疏导师纠正后的风险等级' AFTER `corrected_intent`;
    END IF;
END$$

DELIMITER ;

CALL `upgrade_alert_feedback_correction`();
DROP PROCEDURE IF EXISTS `upgrade_alert_feedback_correction`;

SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'alert_quality_feedback'
  AND COLUMN_NAME IN ('corrected_intent', 'corrected_risk_level');
