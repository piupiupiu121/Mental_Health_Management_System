-- 管理端系统配置
CREATE TABLE IF NOT EXISTS `system_config` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '配置ID',
  `config_key`   VARCHAR(100) NOT NULL COMMENT '配置键',
  `config_value` TEXT         DEFAULT NULL COMMENT '配置值',
  `description`  VARCHAR(255) DEFAULT NULL COMMENT '配置说明',
  `update_by`    BIGINT       DEFAULT NULL COMMENT '最后修改管理员ID',
  `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_system_config_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统配置表';

INSERT INTO `system_config` (`config_key`, `config_value`, `description`) VALUES
  ('alert.sla.high', '2', '高风险预警响应时限（小时）'),
  ('alert.sla.medium', '12', '中风险预警响应时限（小时）'),
  ('alert.sla.low', '24', '低风险预警响应时限（小时）'),
  ('report.export.maxRows', '5000', '单次报表导出最大记录数'),
  ('knowledge.sync.batchSize', '100', '知识库批量同步批次大小'),
  ('system.hotline', '400-161-9995', '平台展示的心理援助热线')
ON DUPLICATE KEY UPDATE description = VALUES(description);