-- =====================================================
-- MindBridge 预警模块表结构
-- 数据库: psy_guidance
-- =====================================================

-- 预警记录表（AI 风险检测触发，疏导师端「预警工作台」数据源）
CREATE TABLE IF NOT EXISTS `alert_record` (
  `id`                    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '预警ID',
  `user_id`               BIGINT       NOT NULL COMMENT '触发预警的来访者用户ID',
  `session_id`            BIGINT       DEFAULT NULL COMMENT '触发预警的对话会话ID',
  `message_id`            BIGINT       DEFAULT NULL COMMENT '触发预警的对话消息ID',
  `risk_level`            VARCHAR(20)  NOT NULL COMMENT '风险等级: high/medium/low',
  `status`                VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT '状态: pending待处理/processing处理中/closed已结案/ignored已忽略',
  `trigger_content`       TEXT         COMMENT '触发预警的脱敏内容摘要',
  `risk_keywords`         VARCHAR(500) DEFAULT NULL COMMENT '命中的风险关键词（逗号分隔）',
  `judge_basis`           VARCHAR(1000) DEFAULT NULL COMMENT '风险判定依据摘要',
  `assigned_counselor_id` BIGINT       DEFAULT NULL COMMENT '接警疏导师用户ID',
  `handled_at`            DATETIME     DEFAULT NULL COMMENT '接警/处理时间',
  `closed_at`             DATETIME     DEFAULT NULL COMMENT '结案时间',
  `create_time`           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`),
  KEY `idx_status_level` (`status`, `risk_level`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预警记录表';
