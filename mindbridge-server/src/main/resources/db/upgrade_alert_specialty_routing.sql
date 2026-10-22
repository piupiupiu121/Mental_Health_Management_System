-- MindBridge 预警精准分发升级脚本
-- 适用：MySQL 8.0+，数据库 psy_guidance
--
-- 说明：
-- 1. user.specialties 保存路由用标准编码，例如 anxiety,depression,sleep。
-- 2. counselor_profile.specialties 继续保存展示用文本；资料更新时由后端同步到 user.specialties。
-- 3. alert_record.issue_type 保存 AI/规则识别出的问题领域。

DROP PROCEDURE IF EXISTS `upgrade_alert_specialty_routing`;

DELIMITER $$

CREATE PROCEDURE `upgrade_alert_specialty_routing`()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'user'
          AND COLUMN_NAME = 'specialties'
    ) THEN
        ALTER TABLE `user`
            ADD COLUMN `specialties` VARCHAR(255) NULL
                COMMENT '路由用擅长方向，逗号分隔的标准编码'
                AFTER `email`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND COLUMN_NAME = 'issue_type'
    ) THEN
        ALTER TABLE `alert_record`
            ADD COLUMN `issue_type` VARCHAR(50) NULL
                COMMENT '问题领域：anxiety,depression,sleep,relationship,stress,family,academic,work,grief,crisis,other'
                AFTER `risk_score`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND COLUMN_NAME = 'assigned_at'
    ) THEN
        ALTER TABLE `alert_record`
            ADD COLUMN `assigned_at` DATETIME NULL
                COMMENT '最近一次自动或手动分配时间'
                AFTER `assigned_counselor_id`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND COLUMN_NAME = 'issue_confidence'
    ) THEN
        ALTER TABLE `alert_record`
            ADD COLUMN `issue_confidence` DECIMAL(4,3) NULL
                COMMENT 'AI 问题领域判定置信度'
                AFTER `issue_type`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND COLUMN_NAME = 'classification_source'
    ) THEN
        ALTER TABLE `alert_record`
            ADD COLUMN `classification_source` VARCHAR(20) NULL
                COMMENT '问题领域来源：ai/rule'
                AFTER `issue_confidence`;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND INDEX_NAME = 'idx_alert_issue_type'
    ) THEN
        ALTER TABLE `alert_record`
            ADD INDEX `idx_alert_issue_type` (`issue_type`);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'alert_record'
          AND INDEX_NAME = 'idx_counselor_status'
    ) THEN
        ALTER TABLE `alert_record`
            ADD INDEX `idx_counselor_status` (`assigned_counselor_id`, `status`);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'user'
          AND INDEX_NAME = 'idx_role_status'
    ) THEN
        ALTER TABLE `user`
            ADD INDEX `idx_role_status` (`role`, `status`);
    END IF;
END$$

DELIMITER ;

CALL `upgrade_alert_specialty_routing`();
DROP PROCEDURE IF EXISTS `upgrade_alert_specialty_routing`;

-- 将已有疏导师展示用擅长方向转换为路由标准编码。
UPDATE `user` u
JOIN `counselor_profile` cp ON cp.`counselor_id` = u.`id`
SET u.`specialties` = TRIM(BOTH ',' FROM
    REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
    REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
        cp.`specialties`,
        '焦虑调节', 'anxiety'), '焦虑', 'anxiety'),
        '抑郁情绪', 'depression'), '抑郁', 'depression'),
        '睡眠问题', 'sleep'), '失眠', 'sleep'), '睡眠', 'sleep'),
        '人际关系', 'relationship'), '关系', 'relationship'), '情感', 'relationship'),
        '情绪压力', 'stress'), '压力', 'stress'),
        '亲子', 'family'), '家庭', 'family'),
        '学业', 'academic'), '考试', 'academic'), '学习', 'academic'),
        '职场', 'work'), '工作', 'work'),
        '危机干预', 'crisis'), '自我成长', 'other')
    )
WHERE u.`role` = 'counselor'
  AND (u.`specialties` IS NULL OR u.`specialties` = '')
  AND cp.`specialties` IS NOT NULL;

-- 按已有风险关键词回填问题领域，便于历史预警进入新的路由和筛选体系。
UPDATE `alert_record`
SET `issue_type` = CASE
    WHEN `risk_keywords` REGEXP '想死|轻生|自杀|自伤|自残|跳楼|割腕|不想活' THEN 'crisis'
    WHEN `risk_keywords` REGEXP '失眠|睡不着|睡眠' THEN 'sleep'
    WHEN `risk_keywords` REGEXP '抑郁|低落|绝望|无价值' THEN 'depression'
    WHEN `risk_keywords` REGEXP '焦虑|紧张|恐惧|害怕' THEN 'anxiety'
    WHEN `risk_keywords` REGEXP '分手|恋爱|伴侣|人际关系|吵架' THEN 'relationship'
    WHEN `risk_keywords` REGEXP '家庭|父母|家人|亲子' THEN 'family'
    WHEN `risk_keywords` REGEXP '考试|学习|学业|学校' THEN 'academic'
    WHEN `risk_keywords` REGEXP '工作|职场|加班|同事|领导' THEN 'work'
    WHEN `risk_keywords` REGEXP '去世|离世|丧失|哀伤' THEN 'grief'
    WHEN `risk_keywords` REGEXP '压力|崩溃|撑不住|烦躁' THEN 'stress'
    ELSE 'other'
END
WHERE `issue_type` IS NULL OR `issue_type` = '';

UPDATE `alert_record`
SET `classification_source` = 'rule'
WHERE `issue_type` IS NOT NULL
  AND `classification_source` IS NULL;

-- 为历史已分配预警补齐分配时间，供超时释放任务判断。
UPDATE `alert_record`
SET `assigned_at` = COALESCE(`update_time`, `create_time`)
WHERE `assigned_counselor_id` IS NOT NULL
  AND `assigned_at` IS NULL;

-- 校验结果
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('user', 'alert_record')
  AND COLUMN_NAME IN ('specialties', 'issue_type', 'issue_confidence', 'classification_source', 'assigned_at');
