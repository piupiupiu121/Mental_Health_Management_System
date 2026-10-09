-- =====================================================
-- MindBridge 案例反馈模块
-- 数据库: psy_guidance
-- 规则: 每个预警案例一条反馈；评分修改保留历史；附件访问需鉴权
-- =====================================================

CREATE TABLE IF NOT EXISTS `case_feedback` (
  `id`                   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '反馈ID',
  `alert_id`             BIGINT       NOT NULL COMMENT '关联预警ID',
  `user_id`              BIGINT       NOT NULL COMMENT '来访者用户ID',
  `counselor_id`         BIGINT       DEFAULT NULL COMMENT '当前接警疏导师ID',
  `overall_score`        TINYINT      NOT NULL COMMENT '总体评分1-5',
  `response_speed_score` TINYINT      NOT NULL COMMENT '响应速度1-5',
  `professionalism_score` TINYINT     NOT NULL COMMENT '专业程度1-5',
  `communication_score`  TINYINT      NOT NULL COMMENT '沟通体验1-5',
  `helpfulness_score`    TINYINT      NOT NULL COMMENT '实际帮助程度1-5',
  `comment`              TEXT         DEFAULT NULL COMMENT '文字意见',
  `status`               VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT 'pending待处理/read已读/replied已回复/processed已处理',
  `version`              INT          NOT NULL DEFAULT 1 COMMENT '当前反馈版本',
  `first_submitted_at`   DATETIME     NOT NULL COMMENT '首次提交时间',
  `last_submitted_at`    DATETIME     NOT NULL COMMENT '最近提交/更新时间',
  `create_time`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_feedback_alert` (`alert_id`),
  KEY `idx_feedback_user` (`user_id`),
  KEY `idx_feedback_counselor_status` (`counselor_id`, `status`),
  KEY `idx_feedback_update_time` (`update_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='案例反馈主表';

CREATE TABLE IF NOT EXISTS `case_feedback_history` (
  `id`                   BIGINT   NOT NULL AUTO_INCREMENT COMMENT '历史ID',
  `feedback_id`          BIGINT   NOT NULL COMMENT '反馈ID',
  `version`              INT      NOT NULL COMMENT '版本号',
  `overall_score`        TINYINT  NOT NULL,
  `response_speed_score` TINYINT  NOT NULL,
  `professionalism_score` TINYINT NOT NULL,
  `communication_score`  TINYINT  NOT NULL,
  `helpfulness_score`    TINYINT  NOT NULL,
  `comment`              TEXT     DEFAULT NULL,
  `change_type`          VARCHAR(20) NOT NULL DEFAULT 'CREATE' COMMENT 'CREATE/UPDATE',
  `changed_by`           BIGINT   NOT NULL COMMENT '修改人用户ID',
  `create_time`          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_feedback_version` (`feedback_id`, `version`),
  KEY `idx_feedback_history_time` (`feedback_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='案例反馈评分历史表';

CREATE TABLE IF NOT EXISTS `case_feedback_message` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  `feedback_id`   BIGINT       NOT NULL COMMENT '反馈ID',
  `alert_id`      BIGINT       NOT NULL COMMENT '预警ID',
  `sender_id`     BIGINT       DEFAULT NULL COMMENT '发送人ID，系统消息为空',
  `sender_role`   VARCHAR(20)  NOT NULL COMMENT 'user/counselor/admin/system',
  `message_type`  VARCHAR(20)  NOT NULL DEFAULT 'normal' COMMENT 'normal/system',
  `content`       TEXT         DEFAULT NULL COMMENT '消息内容(AES加密，系统消息可空)',
  `is_read`       TINYINT      NOT NULL DEFAULT 0 COMMENT '接收方是否已读',
  `read_at`       DATETIME     DEFAULT NULL,
  `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_feedback_message` (`feedback_id`, `create_time`),
  KEY `idx_feedback_alert_message` (`alert_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='案例反馈多轮沟通消息表';

CREATE TABLE IF NOT EXISTS `case_feedback_attachment` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '附件ID',
  `feedback_id`   BIGINT       NOT NULL COMMENT '反馈ID',
  `history_id`    BIGINT       DEFAULT NULL COMMENT '评分版本附件',
  `message_id`    BIGINT       DEFAULT NULL COMMENT '沟通消息附件',
  `uploader_id`   BIGINT       NOT NULL COMMENT '上传人ID',
  `original_name` VARCHAR(255) NOT NULL COMMENT '原始文件名',
  `stored_name`   VARCHAR(255) NOT NULL COMMENT '服务端存储文件名',
  `storage_path`  VARCHAR(500) NOT NULL COMMENT '服务端相对路径',
  `content_type`  VARCHAR(120) DEFAULT NULL COMMENT 'MIME类型',
  `file_size`     BIGINT       NOT NULL COMMENT '文件大小字节',
  `sha256`        CHAR(64)     DEFAULT NULL COMMENT '文件摘要',
  `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_feedback_attachment` (`feedback_id`, `create_time`),
  KEY `idx_feedback_history_attachment` (`history_id`),
  KEY `idx_feedback_message_attachment` (`message_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='案例反馈附件表';

CREATE TABLE IF NOT EXISTS `case_feedback_notification` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '通知ID',
  `feedback_id`    BIGINT       DEFAULT NULL COMMENT '反馈ID',
  `alert_id`       BIGINT       DEFAULT NULL COMMENT '预警ID',
  `recipient_id`   BIGINT       NOT NULL COMMENT '接收人ID',
  `recipient_role` VARCHAR(20)  NOT NULL COMMENT 'user/counselor/admin',
  `type`           VARCHAR(40)  NOT NULL COMMENT '通知类型',
  `title`          VARCHAR(120) NOT NULL COMMENT '通知标题',
  `content`        VARCHAR(500) DEFAULT NULL COMMENT '通知摘要',
  `is_read`        TINYINT      NOT NULL DEFAULT 0 COMMENT '0未读/1已读',
  `read_at`        DATETIME     DEFAULT NULL,
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_feedback_notification_recipient` (`recipient_id`, `recipient_role`, `is_read`),
  KEY `idx_feedback_notification_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='案例反馈站内通知表';

CREATE TABLE IF NOT EXISTS `alert_transfer_log` (
  `id`                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '转派日志ID',
  `alert_id`           BIGINT       NOT NULL COMMENT '预警ID',
  `feedback_id`        BIGINT       DEFAULT NULL COMMENT '反馈ID',
  `from_counselor_id`  BIGINT       DEFAULT NULL COMMENT '原接警疏导师ID',
  `to_counselor_id`    BIGINT       NOT NULL COMMENT '新接警疏导师ID',
  `operator_id`        BIGINT       NOT NULL COMMENT '执行转派的管理员ID',
  `reason`             VARCHAR(500) DEFAULT NULL COMMENT '转派原因',
  `create_time`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_transfer_alert` (`alert_id`, `create_time`),
  KEY `idx_transfer_to` (`to_counselor_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预警案例转派日志表';