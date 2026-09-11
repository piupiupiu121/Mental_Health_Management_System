USE psy_guidance;

-- ============================================================
-- MindBridge 人工跟进演示数据（INSERT IGNORE，可重复执行）
-- ============================================================
INSERT IGNORE INTO alert_record
(id, user_id, session_id, message_id, risk_level, status, trigger_content, risk_keywords, judge_basis,
 assigned_counselor_id, handled_at, closed_at, create_time, update_time) VALUES
(9001, 1, 35, 151, 'high', 'processing', '我感觉活着没什么意义了，最近一直失眠，甚至冒出过轻生的念头，不知道该怎么办……', '轻生,绝望,失眠,无意义', '关键词规则命中「轻生/无意义」且大模型二次语义判断为高风险：明确表达自伤风险，需立即人工介入', 4, '2026-07-27 16:40:00', NULL, '2026-07-27 16:31:00', '2026-07-27 16:40:00'),
(9002, 7, 41, 169, 'medium', 'processing', '最近工作压力很大，情绪总是控制不住，有时候特别想摔东西发泄，怕自己伤害到别人……', '情绪失控,压力,发泄', '命中关键词「情绪失控」，模型判定为中风险：情绪波动明显，建议持续关注并安排回访', 4, '2026-08-29 13:00:00', NULL, '2026-08-29 12:51:00', '2026-08-29 13:05:00'),
(9003, 3, NULL, NULL, 'low', 'processing', '最近有点焦虑，主要是考试临近，压力比较大，想找人聊聊缓解一下。', '焦虑,压力', '模型判定为低风险：轻度焦虑，暂无自伤/伤人信号，建议常规跟进', 4, NOW() - INTERVAL 90 MINUTE, NULL, NOW() - INTERVAL 2 HOUR, NOW() - INTERVAL 90 MINUTE),
(9004, 7, NULL, NULL, 'medium', 'closed', '和家人吵架后情绪低落，出现过几次失眠，怀疑自己是不是抑郁了……', '抑郁,失眠,低落', '关键词命中「抑郁/失眠」，模型判定为中风险：建议人工评估并持续跟进', 4, '2026-08-20 17:00:00', '2026-08-20 18:00:00', '2026-08-20 16:30:00', '2026-08-20 18:00:00'),
(9005, 3, NULL, NULL, 'high', 'pending', '最近总觉得自己是别人的累赘，活着没有价值，有时候站在窗边会想跳下去……', '累赘,无价值,轻生', '关键词命中「轻生/无价值」且模型二次判断为高风险：存在自伤可能，等待人工接警', NULL, NULL, NULL, NOW() - INTERVAL 25 MINUTE, NOW() - INTERVAL 25 MINUTE);

-- 标记触发消息，供脱敏会话查看高亮
UPDATE conversation_message SET is_alert_trigger = 1 WHERE id IN (151, 169);

-- 跟进记录（复用既有 alert_follow_up 表）
INSERT IGNORE INTO alert_follow_up
(id, alert_id, counselor_id, action_type, follow_up_content, referral_resource, next_callback_time, create_time) VALUES
(8001, 9001, 4, 'FOLLOW_UP', '已完成首次线上安抚沟通，来访者情绪较平稳，已约定保持联系。', NULL, NULL, '2026-07-27 17:00:00'),
(8002, 9002, 4, 'RETURN_VISIT', '已电话回访，情绪尚可；计划再次确认，需按时提醒。', NULL, NOW() - INTERVAL 30 MINUTE, NOW() - INTERVAL 1 DAY),
(8003, 9002, 4, 'ESCALATION', '向来访者推送危机热线资源，建议持续关注。', '全国心理援助热线 400-161-9995', NULL, '2026-08-29 13:05:00'),
(8004, 9003, 4, 'FOLLOW_UP', '首次跟进：建议预约线下心理咨询，等待来访者反馈。', NULL, NULL, NOW() - INTERVAL 90 MINUTE),
(8005, 9004, 4, 'CLOSE', '经过多轮跟进，来访者状态稳定，同意结案。', NULL, NULL, '2026-08-20 18:00:00');

-- 在线沟通演示消息（内容 AES 加密存储）
INSERT IGNORE INTO alert_communication
(id, alert_id, user_id, counselor_id, sender_type, content, is_read, read_at, create_time) VALUES
(7001, 9001, 1, 4, 'counselor', 'Q6NaV+k1SRDsCg008Rqq01FN5iy9+X++KgaBkiJkGT1TKNL6m1zvlgYrmyeX9hpg5W4O0UBO0P+GU+4XarZl/UFrusglWTBVXik4F/gU63agMfXsK1hxLhUi5EjLWjQNrvYmjT3pzyrt3EM7liXopBt+wLzStfPSMd3fH0B88i7gXtTIXbpJORZS9yeiGfHXNTFC12MnZ3xbNE9nh/4+0Jtmqy/Wl0aPhLB2niYhEvA=', 1, '2026-07-27 17:00:00', '2026-07-27 16:45:00'),
(7002, 9001, 1, 4, 'user', 'PlC8bCFEmzeY8CBBpa8iEJben78SoE6O+YpKEDs/JRjiqkZYyBhEi4QzzA/0Ivc5c12iUUu/PSqwUcfxsSJAcslV95qbqpQnfErYiCXUKOrZMTC6yQ3SG43G4rx0ZUvm6gp3jlFuPYQe8E1loNNhdA==', 1, '2026-07-27 17:20:00', '2026-07-27 17:00:00'),
(7003, 9001, 1, 4, 'counselor', '+ZXcCOh+Qdii2VFDOIAcNv5jizS/ursNuiMg4FUq6+KMtoCk7k+4zjVJbjjO+9tbj3AQVwxDSAYBJLvdQl/1B2aQ/Dtq91YiQxpIFAaADTpcYeuKzIqylL8D5KjYtVGzjhvyiUBx8jckvdkSpEA7NdaPs8ILBi6A+OIp9IUZDvg5/dur591lQzzoQsZRpwj5YfRkkzKK6t3DT4ZRaaoAIndsrOeMiUUQoMIuO5wscfvqBx1Y2Qp63v4+E+63EDESZQxpJneZ0lmojuVWWg701G231UXGzQM5AdtK6q8g5EY=', 0, NULL, '2026-07-27 17:10:00'),
(7004, 9002, 7, 4, 'system', '89NPCkZR2WokYweYJVXWjOYYvIPhOFupICV7CM9tnlTVNnx4oswE5IpKgfvAG4fFAnfShAaiGFmTlI5ZMqBqTf8itt/H1BvKMB41bqzP+6IV8aJiVBo4tkjTkBlsO/htqE56gncZg14FGI23zqkXQHdsrOeMiUUQoMIuO5wscfvOZzxG1fnm6s6Y2gdH8qEbUqhb6vjqACmERP4TdJ9uMw==', 0, NULL, '2026-08-29 13:05:00'),
(7005, 9004, 7, 4, 'system', '89NPCkZR2WokYweYJVXWjHQOP0quo3FoBWtiteifDF7Oh7i2/jC2jAy4FGeDRtCTlHKcmL4hq/QLg7hul6B0P5C4Qdt1Wt4flx9r+bsx9c6kBslJsyKWpUG3NtYv+Affcqq4DZECgE0zhmay3d9DAhk3wizL9g5a/ca4KrLyhxiNQ/2limrMW2hPyqXSpMeQ6jnz9JESDSKSmJsRreds+w==', 1, '2026-08-20 18:05:00', '2026-08-20 18:00:00');
