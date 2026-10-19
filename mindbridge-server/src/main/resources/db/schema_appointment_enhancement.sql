CREATE TABLE IF NOT EXISTS `counselor_profile` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '资料ID',
  `counselor_id` BIGINT NOT NULL COMMENT '心理疏导师用户ID',
  `specialties` VARCHAR(255) DEFAULT NULL COMMENT '擅长方向，逗号分隔',
  `introduction` VARCHAR(1000) DEFAULT NULL COMMENT '个人简介',
  `experience_years` INT NOT NULL DEFAULT 0 COMMENT '从业年限',
  `consultation_modes` VARCHAR(100) DEFAULT NULL COMMENT '支持方式: text,voice,video',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_counselor_profile` (`counselor_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='心理疏导师资料';

CREATE TABLE IF NOT EXISTS `counselor_schedule` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '排班ID',
  `counselor_id` BIGINT NOT NULL COMMENT '心理疏导师用户ID',
  `weekday` TINYINT NOT NULL COMMENT '星期: 1-7',
  `start_time` TIME NOT NULL COMMENT '开始时间',
  `end_time` TIME NOT NULL COMMENT '结束时间',
  `enabled` TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_schedule_counselor_weekday` (`counselor_id`, `weekday`, `enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='心理疏导师每周排班';

CREATE TABLE IF NOT EXISTS `appointment_notification` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '通知ID',
  `recipient_id` BIGINT NOT NULL COMMENT '接收用户ID',
  `appointment_id` BIGINT DEFAULT NULL COMMENT '关联预约ID',
  `type` VARCHAR(32) NOT NULL COMMENT '通知类型',
  `title` VARCHAR(100) NOT NULL COMMENT '通知标题',
  `content` VARCHAR(500) NOT NULL COMMENT '通知内容',
  `is_read` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已读',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_notification_recipient_read` (`recipient_id`, `is_read`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='预约站内通知';
