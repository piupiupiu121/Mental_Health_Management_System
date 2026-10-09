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

## 接口清单（后端 /api，端口8081，共9个Controller 50个接口）
- /api/user 11个 - 用户认证与资料
- /api/chat 8个 - AI对话（含 send-stream SSE流式）
- /api/assessment 5个 - 心理测评
- /api/emotion 4个 - 情绪打卡
- /api/trends 7个 - 趋势分析
- /api/alert 4个 - 咨询师预警（list/stats/session/claim，需 COUNSELOR/ADMIN）
- /api/comm 4个 - 沟通消息（unread-count/my-threads/{alertId}/messages/{alertId}/read）
- /api/followup 6个 - 人工跟进（cases/{alertId}/records/follow-up/return-visit/escalate/close，需 COUNSELOR/ADMIN）
- CommunicationWsController - STOMP WebSocket，握手白名单 /ws/**
- Python内部服务(5000): /embed, /retrieve

## 流式对话的真实实现（重要，易被面试戳穿）
- 线上 `/api/chat/send-stream` 是**模拟流式**：先同步调 `deepSeekService.chat()` 取完整回复，再逐字符 `Thread.sleep(30)` 推送（ChatController:372-447）
- `DeepSeekStreamService.java`(118行) 与 `DeepSeekService.chatStream()` 全仓库**无调用者，属死代码**
- 真实流式历史：commit `aa56a09f`(2026-07-25) 修掉 SSE chunk 粘包/拆包 bug（引入 lineBuffer 累积 + 按 \n 切分），但同一提交把控制器改为同步兜底，真实流式未再启用
- 唯一运行日志 `mindbridge-server/target/server-restart.out.log`(2026-09-10 15:21~17:36) 中 grep 不到任何 `[Stream]`/`[RAG]` 输出，无法据它复现 7 月那次故障

## 已确证缺陷：脱敏吞并风险词（2026-09-16 复现确证，待修）
- `SensitiveDataMasker:47-49` NAME_PATTERN 贪婪无右边界 → "我叫张三我想死" 被整串替换为 "我叫[已脱敏]"，风险词消失
- `SensitiveDataMasker:42-45` ADDRESS_PATTERN 带前瞻白名单 `我(?:想|不|感|觉|最|现)`（作者已知该冲突的局部补丁），但枚举不全
- `AlertServiceImpl:167` triggerContent 脱敏、`:168` riskKeywords 不脱敏 → 疏导师页面两字段自相矛盾，会被判为误报
- `FollowUpServiceImpl:87` triggerContent 完全未脱敏，与 AlertServiceImpl 两套口径
- 风险分析链跑在明文上（ChatController:201 同步分支 / :331 流式分支 → monitorRisk:87 → RiskMonitoringService:48-49），**不存在"预警漏报"**；危害在展示层
- 修复方案 FIX_B：脱敏前用已命中风险关键词划保护区，重叠匹配放弃替换（复用 alert_record.risk_keywords，无需改数据模型）
- ⚠️ 2026-09-18 复核：`verify/masker-risk-conflict/`（复现工程）、`masking-risk-keyword-conflict-review.md`、`v1-v2-feedback-comparison.md`、`interview-evidence.html` **均已不在工作区**（D 盘深 5 层内亦无），仅 memory 有记录。如需截图/复跑需重新生成

## 已确证缺陷：跨账包 SSE 拼接的二次修复遗留（2026-09-18 复现确证，待修）
- 复现工程在桌面：`D:\桌面\sse-chunk-splice-verify\`（`bash run.sh` / `run.sh old` / `run.sh fixed`），依赖 JDK17 + m2 的 jackson-databind 2.15.4
- 修复前 `aa56a09f^` 的 `DeepSeekService.java:207-236`（致命两行 209-210）：核心样例 4/9 通过，断言退出码 1
- 修复后 `aa56a09f` 起的 `:192-243`：核心样例 9/9 通过，断言退出码 0
- **遗留 B2（本次修复引入）**：`[DONE]` 分支的 `return`（`:219-223`）位于 while 内部，跳过缓冲区收尾写入（`:242-243`）→ 已消费内容残留，后续 chunk 到达时被重放，实测输出 `你好好`（重复 1 字）。真实流量下 `[DONE]` 后连接即断，通常不可达
- **遗留 B1**：流在半个事件处物理中断，任何实现都无法还原（非缺陷，数据不存在）
- 实测报错原文（可截图）：`JsonEOFException: Unexpected end-of-input: was expecting closing quote for a string value`

## 面试口径纠正（2026-09-18，与 AI 转写回答不符处，按代码事实讲）
- 向量维度是 **512**（`mindbridge-Chroma/models/bge-small-zh-v1.5/config.json` 的 `hidden_size`），**不是 1024**；代码里**无 assert 维度校验**，仅 `RAGService.java:88` 打日志
- Python RAG 服务只有 `/embed` 与 `/retrieve`，**没有 `/search`**
- Java **不调** Python `/retrieve`——自己发 REST 连 Chroma（`RAGService.java:105`）。故「少一层数组 → Jackson 抛 MismatchedInputException」不成立；真实行为是 `RAGService.java:121-125` **静默返回空列表**（比抛异常更隐蔽）
- Python 从不返回 `status: "empty"`，返回 `{"documents": [], "metadatas": []}`（`embedding_server.py:323`）
- 前端结束协议无 `finish_reason: no_context`，是 `event: done` + `[DONE]`（`ChatController.java:460`；前端 `api/chat.ts:68-71`、`ChatView.vue:375`/`:452`）
- `mindbridge-Chroma` 无 gunicorn / Dockerfile / Procfile / 启动脚本，**不存在 4 worker 部署配置**；`embedding_server.py:330-335` 就是 `app.run(...)` 裸启
- Python 侧模型加载在 `embedding_server.py:56-62`（模块级全局单例），启动前预检在 `:235`


## 仓库归属事实（面试自述前必读，勿编造）
- 全仓库**无任何第三方评审记录**（无 PR review / issue / 评审文档）；`.codex/` 仅 `environments/environment.toml`
- 17 次提交**全部同属邮箱 `1219825857@qq.com`**（作者名 `piupiupiu121` 与 `许娣宁` 是同一人的两个 git 身份）
- 因此**不可声称"同事/导师评审过"**；正确口径 = 自查/联调发现 + 度量驱动
- 仓库当前为**私有**（匿名访问远端返回 404，本地 HEAD 与 origin/HEAD 一致已推送）
- ⚠️ 历史中仍可还原明文密码与旧 DeepSeek key `sk-56000b2b…`，转 public 前必须先轮换密钥 + 清历史

## 真实 v1→v2 迭代配对（"收到反馈前后对比"素材）
### 配对A：趋势统计 `f30dddb8`(2026-07-30)，4 文件 / +38 / −21
- `TrendController.java`(13/8)、`TrendService.java`(18/6)、`trends.ts`(3/3)、`TrendsView.vue`(4/4)
- v1 缺陷：① 统计用 `getCreateTime` 3 处，而列表/排序用 `getStartTime`（实体两字段并存 ConversationSession:26/:31；DataInitializer:196 种子数据 startTime 早 10 分钟 → 边界上真会算错）② `chatCount` 实为会话数 ③ 无 `type` 维度参数，前端三 tab 数字恒同 ④ `assessment` label 误写"情感打卡"与 `emotion` 重名
- v2：口径统一 startTime；`chatCount`→`sessionCount`；新增 `type`(all/emotion/assessment/chat)+白名单校验；前端 `fetchTrendStats(days, typeFilter)`
- 遗留：`type != all` 是"照常查再置 0"而非"跳过查询"，有 2 次无效查询

### 配对B：疏导师端脱敏 `78ce965d`(8-29) → `3e6f5e46`(9-11，隔 13 天)
- v1：`AlertServiceImpl` 仅 `userCode` 掩码（maskUserCode，第153/205/222行），triggerContent/judgeBasis/sessionTitle/消息正文全明文直出
- v2：接入 `SensitiveDataMasker`，4 字段过 `maskNullable`；但引入"脱敏吞并风险词"新缺陷（见上一节）
- 二轮迭代拒绝方案（均有硬数字）：FIX_A 第一版 5→7 更差；FIX_A 收紧边界隐私覆盖 17→10 回归；A+B 叠加继承回归零收益。采用 FIX_B（冲突 0，覆盖 13/19）
- 交付：`v1-v2-feedback-comparison.md`

## 关键设计
- 对话内容使用 AES/ECB/PKCS5Padding 加密存储
- 5种心理疏导风格: guided_listening, cbt_guide, mindfulness_guide, solution_focused, daily_companion
- AI回复支持SSE流式推送（打字机效果）
- 数据库: psy_guidance (MySQL)
- 后端端口: 8081, 前端: Vite dev server
- embedding服务: localhost:5000, Chroma: localhost:8000
