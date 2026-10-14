-- 管理端内容管理：测评题目启停状态
ALTER TABLE `assessment_question`
  ADD COLUMN `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1启用/0停用' AFTER `dimension`;