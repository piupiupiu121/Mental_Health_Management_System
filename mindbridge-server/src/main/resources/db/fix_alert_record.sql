-- ============================================================
-- MindBridge 修复脚本：alert_record 表按 AlertRecord 实体补齐缺失列
-- 适用：MySQL 8（不支持 ADD COLUMN IF NOT EXISTS，用存储过程实现幂等）
-- 执行：mysql --default-character-set=utf8mb4 -u root -p psy_guidance -e "source <本文件路径>"
-- 说明：可重复执行，已存在的列会自动跳过。
-- ============================================================

USE psy_guidance;

DROP PROCEDURE IF EXISTS `fix_alert_record_columns`;

DELIMITER $$
CREATE PROCEDURE `fix_alert_record_columns`()
BEGIN
    -- 1. 触发预警的脱敏内容摘要（实体字段 triggerContent -> trigger_content）
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alert_record' AND COLUMN_NAME = 'trigger_content') THEN
        ALTER TABLE `alert_record` ADD COLUMN `trigger_content` TEXT NULL COMMENT '触发预警的脱敏内容摘要' AFTER `status`;
    END IF;

    -- 2. 命中的风险关键词（实体字段 riskKeywords -> risk_keywords）
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alert_record' AND COLUMN_NAME = 'risk_keywords') THEN
        ALTER TABLE `alert_record` ADD COLUMN `risk_keywords` VARCHAR(500) NULL COMMENT '命中的风险关键词（逗号分隔）' AFTER `trigger_content`;
    END IF;

    -- 3. 风险判定依据摘要（实体字段 judgeBasis -> judge_basis）
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alert_record' AND COLUMN_NAME = 'judge_basis') THEN
        ALTER TABLE `alert_record` ADD COLUMN `judge_basis` VARCHAR(1000) NULL COMMENT '风险判定依据摘要' AFTER `risk_keywords`;
    END IF;

    -- 4. 接警/处理时间（实体字段 handledAt -> handled_at）
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alert_record' AND COLUMN_NAME = 'handled_at') THEN
        ALTER TABLE `alert_record` ADD COLUMN `handled_at` DATETIME NULL COMMENT '接警/处理时间' AFTER `assigned_counselor_id`;
    END IF;

    -- 5. 结案时间（实体字段 closedAt -> closed_at）
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alert_record' AND COLUMN_NAME = 'closed_at') THEN
        ALTER TABLE `alert_record` ADD COLUMN `closed_at` DATETIME NULL COMMENT '结案时间' AFTER `handled_at`;
    END IF;

    -- 6. 更新时间（实体字段 updateTime -> update_time，MyBatis-Plus 自动填充）
    IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alert_record' AND COLUMN_NAME = 'update_time') THEN
        ALTER TABLE `alert_record` ADD COLUMN `update_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间' AFTER `create_time`;
    END IF;

    -- 7.（建议）将 message_id / session_id 改为可空：
    --    实体/演示数据允许预警尚未关联具体会话与消息（当前为 NOT NULL 会导致插入报错）
    IF EXISTS (SELECT 1 FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alert_record'
                 AND COLUMN_NAME = 'message_id' AND IS_NULLABLE = 'NO') THEN
        ALTER TABLE `alert_record` MODIFY COLUMN `message_id` BIGINT NULL COMMENT '触发预警的对话消息ID（可空）';
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alert_record'
                 AND COLUMN_NAME = 'session_id' AND IS_NULLABLE = 'NO') THEN
        ALTER TABLE `alert_record` MODIFY COLUMN `session_id` BIGINT NULL COMMENT '触发预警的对话会话ID（可空）';
    END IF;
END$$
DELIMITER ;

CALL `fix_alert_record_columns`();
DROP PROCEDURE IF EXISTS `fix_alert_record_columns`;

-- 校验：打印最终表结构
DESCRIBE `alert_record`;
