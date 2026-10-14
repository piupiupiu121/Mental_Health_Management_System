-- ============================================================
-- MindBridge 修复脚本：修复因恢复数据导致的 AUTO_INCREMENT 错位
-- 用法：mysql --default-character-set=utf8mb4 -u root -p psy_guidance -e "source <本文件路径>"
-- 原理：将自增值设置为 当前最大 id + 1
-- ============================================================

USE psy_guidance;

-- 情绪打卡表
ALTER TABLE `emotion_checkin` AUTO_INCREMENT = (SELECT MAX(id) + 1 FROM `emotion_checkin`);

-- 心理测评表
ALTER TABLE `psychological_assessment` AUTO_INCREMENT = (SELECT MAX(id) + 1 FROM `psychological_assessment`);

-- 校验（打印当前自增值）
SELECT TABLE_NAME, AUTO_INCREMENT
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('emotion_checkin', 'psychological_assessment');

ALTER TABLE `assessment_question` AUTO_INCREMENT = (SELECT MAX(id) + 1 FROM `assessment_question`);
ALTER TABLE `knowledge_base` AUTO_INCREMENT = (SELECT MAX(id) + 1 FROM `knowledge_base`);
