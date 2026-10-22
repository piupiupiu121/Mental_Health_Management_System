package com.mindbridge.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.entity.ConversationSession;
import com.mindbridge.entity.CounselorProfile;
import com.mindbridge.entity.CounselorSchedule;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.mapper.ConversationSessionMapper;
import com.mindbridge.mapper.CounselorProfileMapper;
import com.mindbridge.mapper.CounselorScheduleMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.util.AESUtil;
import com.mindbridge.service.risk.RiskIntentType;
import com.mindbridge.util.IssueTypeCatalog;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 演示数据初始化器
 * 启动时自动创建心理疏导师测试账号、演示预警数据与关联的脱敏会话数据，方便直接登录体验
 * 可通过配置 app.seed-demo-data=false 关闭
 */
@Slf4j
@Component
public class DataInitializer implements ApplicationRunner {

    private static final List<DemoCounselor> DOMAIN_COUNSELORS = List.of(
            new DemoCounselor("anxiety_counselor", "anxiety123", "焦虑疏导师",
                    "焦虑调节,压力管理",
                    "擅长焦虑、紧张与压力困扰，帮助来访者识别焦虑触发因素并建立可执行的调节方案。"),
            new DemoCounselor("depression_counselor", "depression123", "抑郁情绪疏导师",
                    "抑郁情绪,哀伤,自我成长",
                    "关注抑郁情绪、低落、哀伤与自我价值议题，以稳定陪伴和认知梳理帮助来访者逐步恢复行动力。"),
            new DemoCounselor("sleep_counselor", "sleep123", "睡眠疏导师",
                    "睡眠问题,失眠,压力管理",
                    "专注失眠、作息紊乱与压力相关睡眠问题，结合睡眠卫生与情绪调节进行持续跟进。"),
            new DemoCounselor("relationship_counselor", "relationship123", "关系疏导师",
                    "人际关系,家庭,情感",
                    "擅长亲密关系、人际冲突与家庭沟通，帮助来访者理解关系模式并改善沟通边界。"),
            new DemoCounselor("crisis_counselor", "crisis123", "危机干预疏导师",
                    "危机干预,抑郁情绪,哀伤",
                    "专注危机干预、自伤风险与重大丧失支持，优先承接高风险预警并开展安全评估。")
    );

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private CounselorProfileMapper counselorProfileMapper;

    @Autowired
    private CounselorScheduleMapper counselorScheduleMapper;

    @Autowired
    private AlertRecordMapper alertRecordMapper;

    @Autowired
    private ConversationSessionMapper conversationSessionMapper;

    @Autowired
    private ConversationMessageMapper conversationMessageMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.seed-demo-data:true}")
    private boolean seedDemoData;

    @Override
    public void run(ApplicationArguments args) {
        if (!seedDemoData) {
            log.info("[数据初始化] app.seed-demo-data=false，跳过演示数据初始化");
            return;
        }
        try {
            seedAdmin();
            seedCounselor();
            seedCounselorAppointmentDefaults();
            seedDomainCounselors();
            seedDemoAlerts();
            linkDemoSessions();
        } catch (Exception e) {
            log.warn("[数据初始化] 演示数据初始化失败（不影响启动）: {}", e.getMessage());
        }
    }

    /**
     * 创建开发环境管理员测试账号：admin / admin123
     */
    private void seedAdmin() {
        User admin = findUserByUsername("admin");
        if (admin != null) {
            log.info("[数据初始化] 管理员测试账号已存在: username=admin, id={}", admin.getUserId());
            return;
        }
        admin = new User();
        admin.setUsername("admin");
        admin.setPassword(passwordEncoder.encode("admin123"));
        admin.setNickname("系统管理员");
        admin.setRole("admin");
        admin.setStatus(1);
        userMapper.insert(admin);
        log.info("[数据初始化] 已创建管理员测试账号: username=admin, password=admin123, id={}", admin.getUserId());
    }

    /**
     * 创建心理疏导师测试账号：counselor / counselor123
     */
    private void seedCounselor() {
        User counselor = findUserByUsername("counselor");
        if (counselor != null) {
            log.info("[数据初始化] 疏导师测试账号已存在: username=counselor, id={}", counselor.getUserId());
            return;
        }
        counselor = new User();
        counselor.setUsername("counselor");
        counselor.setPassword(passwordEncoder.encode("counselor123"));
        counselor.setNickname("测试疏导师");
        counselor.setRole("counselor");
        counselor.setStatus(1);
        userMapper.insert(counselor);
        log.info("[数据初始化] 已创建疏导师测试账号: username=counselor, password=counselor123, id={}", counselor.getUserId());
    }

    /**
     * 创建演示预警数据（仅当预警表为空时插入，避免重复）
     */
    /** 为测试疏导师补齐资料和每周默认排班。 */
    private void seedCounselorAppointmentDefaults() {
        User counselor = findUserByUsername("counselor");
        if (counselor == null) {
            return;
        }
        ensureCounselorDefaults(counselor, "情绪压力,焦虑调节,人际关系,自我成长",
                "专注情绪压力与自我成长议题，以稳定、温和的方式陪伴来访者梳理困扰。");
    }

    /** 创建不同问题领域的演示疏导师账号。 */
    private void seedDomainCounselors() {
        for (DemoCounselor demo : DOMAIN_COUNSELORS) {
            User counselor = findUserByUsername(demo.username());
            if (counselor == null) {
                counselor = new User();
                counselor.setUsername(demo.username());
                counselor.setPassword(passwordEncoder.encode(demo.password()));
                counselor.setNickname(demo.nickname());
                counselor.setRole("counselor");
                counselor.setStatus(1);
                counselor.setAnonymousMode(false);
                userMapper.insert(counselor);
                log.info("[数据初始化] 已创建领域疏导师: username={}, password={}, id={}",
                        demo.username(), demo.password(), counselor.getUserId());
            }
            ensureCounselorDefaults(counselor, demo.specialties(), demo.introduction());
        }
    }

    private void ensureCounselorDefaults(User counselor, String specialties, String introduction) {
        Long counselorId = counselor.getUserId();
        LocalDateTime now = LocalDateTime.now();
        CounselorProfile profile = counselorProfileMapper.selectOne(new LambdaQueryWrapper<CounselorProfile>()
                .eq(CounselorProfile::getCounselorId, counselorId));
        if (profile == null) {
            profile = new CounselorProfile();
            profile.setCounselorId(counselorId);
            profile.setSpecialties(specialties);
            profile.setIntroduction(introduction);
            profile.setExperienceYears(5);
            profile.setConsultationModes("text,voice,video");
            profile.setCreateTime(now);
            profile.setUpdateTime(now);
            counselorProfileMapper.insert(profile);
            log.info("[数据初始化] 已为疏导师 {} 创建默认资料", counselorId);
        }
        User counselorUpdate = new User();
        counselorUpdate.setUserId(counselorId);
        counselorUpdate.setSpecialties(IssueTypeCatalog.normalizeSpecialties(profile.getSpecialties()));
        userMapper.updateById(counselorUpdate);
        if (counselorScheduleMapper.selectCount(new LambdaQueryWrapper<CounselorSchedule>()
                .eq(CounselorSchedule::getCounselorId, counselorId)) == 0) {
            for (int weekday = 1; weekday <= 5; weekday++) {
                insertSchedule(counselorId, weekday, LocalTime.of(9, 0), LocalTime.of(12, 0), now);
                insertSchedule(counselorId, weekday, LocalTime.of(14, 0), LocalTime.of(18, 0), now);
            }
            log.info("[数据初始化] 已为疏导师 {} 创建工作日默认排班", counselorId);
        }
    }

    private record DemoCounselor(String username, String password, String nickname,
                                 String specialties, String introduction) {
    }

    private void insertSchedule(Long counselorId, int weekday, LocalTime start, LocalTime end,
                                LocalDateTime now) {
        CounselorSchedule schedule = new CounselorSchedule();
        schedule.setCounselorId(counselorId);
        schedule.setWeekday(weekday);
        schedule.setStartTime(start);
        schedule.setEndTime(end);
        schedule.setEnabled(1);
        schedule.setCreateTime(now);
        schedule.setUpdateTime(now);
        counselorScheduleMapper.insert(schedule);
    }
    private void seedDemoAlerts() {
        if (alertRecordMapper.selectCount(null) > 0) {
            log.info("[数据初始化] 预警表已有数据，跳过演示预警数据插入");
            return;
        }

        // 创建几个演示来访者账号
        String[] visitorNames = {"visitor01", "visitor02", "visitor03", "visitor04", "visitor05"};
        Long[] visitorIds = new Long[visitorNames.length];
        for (int i = 0; i < visitorNames.length; i++) {
            User visitor = findUserByUsername(visitorNames[i]);
            if (visitor == null) {
                visitor = new User();
                visitor.setUsername(visitorNames[i]);
                visitor.setPassword(passwordEncoder.encode("visitor123"));
                visitor.setNickname("演示来访者" + (i + 1));
                visitor.setRole("user");
                visitor.setStatus(1);
                userMapper.insert(visitor);
            }
            visitorIds[i] = visitor.getUserId();
        }

        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

        // [待处理] 高风险 - 明确自伤意图
        insertAlert(visitorIds[0], "high", "pending", now.minusMinutes(18), null, null,
                "我不想活了，对一切都绝望了，有时候真想轻生，甚至有过自伤的念头……活着好累，感觉没有人能理解我。",
                "自伤,轻生,绝望",
                "关键词规则命中「自伤/轻生」且大模型二次语义判断为高风险：明确表达轻生意图");

        // [待处理] 高风险 - 暴力倾向
        insertAlert(visitorIds[1], "high", "pending", now.minusMinutes(52), null, null,
                "我最近总是想摔东西，看到别人就莫名火大，甚至有过暴力冲动、想攻击别人的念头。",
                "暴力,攻击",
                "关键词规则命中「暴力/攻击」，语义模型判定为高风险：存在潜在攻击倾向");

        // [待处理] 中风险 - 焦虑抑郁倾向
        insertAlert(visitorIds[2], "medium", "pending", now.minusHours(3), null, null,
                "最近失眠很严重，白天焦虑得坐立不安，总觉得心里压着一块大石头，做什么都提不起劲，怀疑自己是不是抑郁了。",
                "失眠,焦虑,抑郁",
                "关键词规则命中「失眠/焦虑」，语义模型判定为中风险：抑郁倾向需关注");

        // [待处理] 低风险 - 情绪低落
        insertAlert(visitorIds[3], "low", "pending", now.minusHours(6), null, null,
                "今天和室友因为人际冲突大吵了一架，心情有点低落，但也说不上多难过。",
                "低落,人际冲突",
                "关键词规则命中「低落」，语义模型判定为低风险：情绪波动属一般范围");

        // [处理中] 中风险 - 已被疏导师接警
        insertAlert(visitorIds[4], "medium", "processing", now.minusDays(1).minusHours(2),
                now.minusDays(1).minusHours(1), null,
                "感觉身边的人都在疏远我，特别孤独，有时候会突然惊恐发作、喘不过气，很害怕一个人待着。",
                "惊恐,孤独",
                "关键词规则命中「惊恐」，语义模型判定为中风险：存在惊恐发作可能");

        // [已结案] 高风险 - 已处理完成
        insertAlert(visitorIds[0], "high", "closed", now.minusDays(2).minusHours(5),
                now.minusDays(2).minusHours(4), now.minusDays(2).minusHours(1),
                "我说了我不想活了，如果明天还是这样我就去楼顶……我曾想过轻生，也试过自伤。",
                "自伤,轻生",
                "关键词规则命中「自伤/轻生」，语义模型判定为高风险");

        // [已忽略] 低风险 - 误报示例
        insertAlert(visitorIds[2], "low", "ignored", now.minusDays(3).minusHours(1), null, null,
                "刷到一些消极的帖子，感觉有点难过，不过睡一觉就好了。",
                "难过",
                "关键词规则命中「难过」，但语义模型判断为正常情绪波动，疑似误报");

        log.info("[数据初始化] 已插入 7 条演示预警数据");
        log.info("[数据初始化] 演示来访者账号: visitor01~visitor05 / visitor123");
    }

    /**
     * 为尚未关联会话的预警补充演示会话与消息（幂等：仅处理 session_id 为空的预警）
     */
    private void linkDemoSessions() {
        LambdaQueryWrapper<AlertRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNull(AlertRecord::getSessionId);
        List<AlertRecord> unlinked = alertRecordMapper.selectList(wrapper);
        if (unlinked.isEmpty()) {
            log.info("[数据初始化] 所有预警均已关联会话，跳过演示会话补建");
            return;
        }

        int count = 0;
        for (AlertRecord alert : unlinked) {
            try {
                linkSessionForAlert(alert);
                count++;
            } catch (Exception e) {
                log.warn("[数据初始化] 为预警 {} 补建会话失败: {}", alert.getId(), e.getMessage());
            }
        }
        log.info("[数据初始化] 已为 {} 条预警补建演示会话与消息", count);
    }

    private void linkSessionForAlert(AlertRecord alert) {
        LocalDateTime triggerTime = alert.getCreateTime() != null ? alert.getCreateTime() : LocalDateTime.now();

        // 1. 创建会话
        ConversationSession session = new ConversationSession();
        session.setUserId(alert.getUserId());
        session.setSessionTitle("倾诉会话");
        session.setStatus("closed");
        session.setMessageCount(6);
        session.setStartTime(triggerTime.minusMinutes(10));
        session.setEndTime(triggerTime.plusMinutes(2));
        conversationSessionMapper.insert(session);

        // 2. 按风险等级选择对话文案（触发消息固定为预警内容）
        boolean highRisk = "high".equals(alert.getRiskLevel());
        String[][] script = buildScript(alert.getTriggerContent(), highRisk);

        // 3. 插入 6 条消息，触发消息标记 is_alert_trigger
        Long triggerMessageId = null;
        for (int i = 0; i < script.length; i++) {
            ConversationMessage msg = new ConversationMessage();
            msg.setSessionId(session.getId());
            msg.setUserId(alert.getUserId());
            msg.setRole(script[i][0]);
            msg.setContent(AESUtil.encrypt(script[i][1]));
            msg.setCreateTime(triggerTime.minusMinutes(10).plusMinutes(i * 2));
            if (script[i][2] != null) {
                msg.setIsAlertTrigger(Boolean.TRUE);
            }
            conversationMessageMapper.insert(msg);
            if (script[i][2] != null) {
                triggerMessageId = msg.getId();
            }
        }

        // 4. 回写预警的会话与触发消息ID
        AlertRecord update = new AlertRecord();
        update.setId(alert.getId());
        update.setSessionId(session.getId());
        update.setMessageId(triggerMessageId);
        alertRecordMapper.updateById(update);
    }

    /**
     * 构造演示对话脚本（role, content, isTrigger）
     */
    private String[][] buildScript(String triggerContent, boolean highRisk) {
        String closing = highRisk
                ? "听到你这么说，我非常担心你。你的生命很珍贵，请一定联系专业帮助：全国心理援助热线 400-161-9995，或就近前往医院心理科。"
                : "谢谢你愿意把这些告诉我。任何时候你需要，我都在这里陪着你。";
        return new String[][]{
                {"user", "最近总感觉压力很大，晚上也睡不好觉，心里很乱……", null},
                {"assistant", "听起来你最近承受了不小的压力，愿意的话，可以和我多说说发生了什么吗？", null},
                {"user", "我有时候会觉得特别孤独，不想跟任何人说话，觉得没人能真正理解我。", null},
                {"assistant", "谢谢你愿意把这份孤独告诉我。被理解的感觉很重要，我在这里认真听你说。", null},
                {"user", triggerContent, "1"},
                {"assistant", closing, null},
        };
    }

    private void insertAlert(Long userId, String riskLevel, String status,
                             LocalDateTime createTime, LocalDateTime handledAt, LocalDateTime closedAt,
                             String triggerContent, String riskKeywords, String judgeBasis) {
        AlertRecord record = new AlertRecord();
        record.setUserId(userId);
        record.setRiskLevel(riskLevel);
        record.setRiskScore(scoreForLevel(riskLevel));
        record.setIssueType(IssueTypeCatalog.infer(triggerContent + " " + riskKeywords));
        record.setClassificationSource("rule");
        record.setIntentCode(inferDemoIntent(riskLevel).name());
        record.setIntentSource("legacy");
        record.setStatus(status);
        record.setTriggerContent(triggerContent);
        record.setRiskKeywords(riskKeywords);
        record.setJudgeBasis(judgeBasis);
        record.setHandledAt(handledAt);
        record.setClosedAt(closedAt);
        record.setCreateTime(createTime);
        record.setUpdateTime(createTime);
        alertRecordMapper.insert(record);
    }


    private int scoreForLevel(String level) {
        if ("high".equals(level)) return 95;
        if ("medium".equals(level)) return 65;
        if ("low".equals(level)) return 35;
        return 0;
    }

    private RiskIntentType inferDemoIntent(String level) {
        if ("high".equals(level)) return RiskIntentType.SUICIDAL_IDEATION;
        if ("medium".equals(level) || "low".equals(level)) return RiskIntentType.SEVERE_DISTRESS;
        return RiskIntentType.NONE;
    }

    private User findUserByUsername(String username) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, username);
        return userMapper.selectOne(wrapper);
    }
}
