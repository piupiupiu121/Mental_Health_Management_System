CREATE TABLE IF NOT EXISTS `appointment_communication` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  `appointment_id` BIGINT NOT NULL COMMENT '关联预约ID',
  `user_id` BIGINT NOT NULL COMMENT '来访者用户ID',
  `counselor_id` BIGINT NOT NULL COMMENT '疏导师用户ID',
  `sender_type` VARCHAR(10) NOT NULL COMMENT '发送方: user/counselor/system',
  `content` TEXT NOT NULL COMMENT '消息内容(AES加密存储)',
  `is_read` TINYINT NOT NULL DEFAULT 0 COMMENT '接收方是否已读',
  `read_at` DATETIME NULL DEFAULT NULL COMMENT '已读时间',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  INDEX `idx_appointment_time` (`appointment_id`, `create_time`),
  INDEX `idx_appointment_user_read` (`appointment_id`, `user_id`, `is_read`),
  INDEX `idx_appointment_counselor_read` (`appointment_id`, `counselor_id`, `is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='预约在线沟通消息表';
