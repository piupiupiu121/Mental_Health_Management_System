# MindBridge 项目记忆

## 项目概述
MindBridge（心灵桥梁）- 心理健康管理系统，包含AI心理疏导对话、心理测评、情绪打卡、趋势分析四大核心功能。

## 技术栈
- 后端: Spring Boot 3.2.5 + Java 17 + MyBatis-Plus + MySQL + Redis + Spring Security + JWT
- 前端: Vue 3 + TypeScript + Vite + Element Plus + Pinia + ECharts + Vue Router
- AI: DeepSeek API (deepseek-v4-flash) + RAG (Chroma 向量库 + BAAI/bge-small-zh-v1.5)
- 数据: PsyQA 中文心理健康问答数据集

## 核心模块
1. AI对话疏导: ChatController + DeepSeekService + RAGService + DeepSeekStreamService
2. 心理测评: AssessmentController + AssessmentServiceImpl (PHQ-9抑郁/GAD-7焦虑量表)
3. 情绪打卡: EmotionController + EmotionCheckinService
4. 趋势分析: TrendController + TrendService
5. 用户认证: UserController + UserServiceImpl (JWT + 图形验证码 + 邮箱验证码)
6. RAG知识库: embedding_server.py + import_to_chroma.py (Python Flask服务)
7. 咨询师预警模块: AlertController + api/counselor.ts (预警列表/统计/认领/会话详情)

## 关键设计
- 对话内容使用 AES/ECB/PKCS5Padding 加密存储
- 5种心理疏导风格: guided_listening, cbt_guide, mindfulness_guide, solution_focused, daily_companion
- AI回复支持SSE流式推送（打字机效果）
- 数据库: psy_guidance (MySQL)
- 后端端口: 8081, 前端: Vite dev server
- embedding服务: localhost:5000, Chroma: localhost:8000
