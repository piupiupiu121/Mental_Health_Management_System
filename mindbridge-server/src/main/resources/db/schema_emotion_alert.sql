-- 情绪打卡风险预警扩展
-- 为统一预警表补充来源信息
SET @dbname = DATABASE();
SET @tablename = 'alert_record';

SET @columnname = 'source_type';
SET @ddl = (SELECT IF(
  (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
   WHERE TABLE_SCHEMA = @dbname AND TABLE_NAME = @tablename AND COLUMN_NAME = @columnname) = 0,
  'ALTER TABLE `alert_record` ADD COLUMN `source_type` VARCHAR(32) NOT NULL DEFAULT ''chat'' COMMENT ''预警来源: chat/emotion_checkin/assessment'' AFTER `message_id`',
  'SELECT 1'
));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @columnname = 'source_id';
SET @ddl = (SELECT IF(
  (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
   WHERE TABLE_SCHEMA = @dbname AND TABLE_NAME = @tablename AND COLUMN_NAME = @columnname) = 0,
  'ALTER TABLE `alert_record` ADD COLUMN `source_id` BIGINT DEFAULT NULL COMMENT ''来源记录ID'' AFTER `source_type`',
  'SELECT 1'
));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @columnname = 'risk_score';
SET @ddl = (SELECT IF(
  (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
   WHERE TABLE_SCHEMA = @dbname AND TABLE_NAME = @tablename AND COLUMN_NAME = @columnname) = 0,
  'ALTER TABLE `alert_record` ADD COLUMN `risk_score` INT NOT NULL DEFAULT 0 COMMENT ''风险分值0-100'' AFTER `risk_level`',
  'SELECT 1'
));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS `emotion_risk_evaluation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '判断ID',
  `checkin_id` BIGINT NOT NULL COMMENT '情绪打卡ID',
  `user_id` BIGINT NOT NULL COMMENT '来访者用户ID',
  `risk_level` VARCHAR(20) NOT NULL COMMENT '风险等级: none/low/medium/high',
  `risk_score` INT NOT NULL DEFAULT 0 COMMENT '风险分值0-100',
  `risk_reasons` VARCHAR(1000) DEFAULT NULL COMMENT '判断原因，换行分隔',
  `risk_keywords` VARCHAR(500) DEFAULT NULL COMMENT '命中的风险关键词',
  `window_days` INT NOT NULL DEFAULT 7 COMMENT '趋势判断窗口天数',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_emotion_risk_user_time` (`user_id`, `create_time`),
  KEY `idx_emotion_risk_checkin` (`checkin_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='情绪打卡风险判断记录';
CREATE TABLE IF NOT EXISTS `alert_quality_feedback` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '反馈ID',
  `alert_id` BIGINT NOT NULL COMMENT '预警ID',
  `counselor_id` BIGINT NOT NULL COMMENT '反馈疏导师ID',
  `feedback_type` VARCHAR(20) NOT NULL DEFAULT 'false_positive' COMMENT '反馈类型: false_positive/confirmed',
  `reason` VARCHAR(500) DEFAULT NULL COMMENT '反馈原因',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_alert_quality_feedback` (`alert_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='预警质量反馈';
