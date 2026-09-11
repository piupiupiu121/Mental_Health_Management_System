-- =====================================================
-- MindBridge 在线沟通表结构（人工跟进模块）
-- 数据库: psy_guidance
-- 说明：疏导师与来访者针对某条预警的实时沟通消息，内容 AES 加密存储
-- =====================================================

CREATE TABLE IF NOT EXISTS `alert_communication` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  `alert_id`     BIGINT       NOT NULL COMMENT '关联预警ID',
  `user_id`      BIGINT       NOT NULL COMMENT '来访者用户ID',
  `counselor_id` BIGINT       NOT NULL COMMENT '疏导师用户ID',
  `sender_type`  VARCHAR(10)  NOT NULL DEFAULT 'counselor' COMMENT '发送方: counselor疏导师/user来访者/system系统',
  `content`      TEXT         NOT NULL COMMENT '消息内容(AES加密存储)',
  `is_read`      TINYINT      NOT NULL DEFAULT 0 COMMENT '接收方是否已读: 0未读/1已读',
  `read_at`      DATETIME     DEFAULT NULL COMMENT '已读时间',
  `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
  `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_alert` (`alert_id`),
  KEY `idx_user_read` (`user_id`, `is_read`),
  KEY `idx_counselor_read` (`counselor_id`, `is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预警在线沟通消息表';
