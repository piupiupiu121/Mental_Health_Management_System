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
ON DUPLICATE KEY UPDATE description = VALUES(description);INSERT INTO `system_config` (`config_key`, `config_value`, `description`) VALUES
  ('emotion.alert.windowDays', '7', '情绪趋势判断窗口天数'),
  ('emotion.alert.high.consecutiveSevere', '2', '高风险：连续高强度负面情绪天数'),
  ('emotion.alert.high.negativeDays', '4', '高风险：窗口内负面情绪天数'),
  ('emotion.alert.high.avgIntensity', '4.5', '高风险：负面情绪平均强度'),
  ('emotion.alert.medium.intensity', '5', '中风险：单次负面情绪强度'),
  ('emotion.alert.medium.consecutiveStrong', '2', '中风险：连续负面情绪不少于4分的天数'),
  ('emotion.alert.medium.negativeDays', '4', '中风险：窗口内负面情绪天数'),
  ('emotion.alert.low.intensity', '4', '低风险：单次负面情绪强度'),
  ('emotion.alert.low.negativeDays', '3', '低风险：窗口内负面情绪天数'),
  ('emotion.alert.cooldownHours', '24', '情绪预警结束后再次提醒的冷却小时数')
ON DUPLICATE KEY UPDATE description = VALUES(description);
INSERT INTO `system_config` (`config_key`, `config_value`, `description`) VALUES
  ('emotion.alert.high.severeIntensity', '5', '高风险：高强度负面情绪阈值')
ON DUPLICATE KEY UPDATE description = VALUES(description);
