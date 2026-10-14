-- MindBridge 管理端操作日志
CREATE TABLE IF NOT EXISTS `admin_operation_log` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `admin_id`      BIGINT       NOT NULL COMMENT '管理员ID',
  `module`        VARCHAR(50)  NOT NULL COMMENT '功能模块',
  `action`        VARCHAR(50)  NOT NULL COMMENT '操作动作',
  `target_type`   VARCHAR(50)  DEFAULT NULL COMMENT '目标类型',
  `target_id`     BIGINT       DEFAULT NULL COMMENT '目标ID',
  `summary`       VARCHAR(500) DEFAULT NULL COMMENT '操作摘要',
  `ip`            VARCHAR(64)  DEFAULT NULL COMMENT '客户端IP',
  `user_agent`    VARCHAR(500) DEFAULT NULL COMMENT '客户端标识',
  `success`       TINYINT      NOT NULL DEFAULT 1 COMMENT '1成功/0失败',
  `error_message` VARCHAR(500) DEFAULT NULL COMMENT '失败原因',
  `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_admin_log_admin_time` (`admin_id`, `create_time`),
  KEY `idx_admin_log_module_time` (`module`, `create_time`),
  KEY `idx_admin_log_target` (`target_type`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理员操作审计日志';