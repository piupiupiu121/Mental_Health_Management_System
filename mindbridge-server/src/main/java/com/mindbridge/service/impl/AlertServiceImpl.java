package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mindbridge.dto.AlertQualityFeedbackRequest;
import com.mindbridge.dto.CounselorTransferRequest;
import com.mindbridge.entity.AlertQualityFeedback;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.AlertTransferLog;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.entity.ConversationSession;
import com.mindbridge.entity.EmotionCheckin;
import com.mindbridge.entity.EmotionRiskEvaluation;
import com.mindbridge.entity.User;
import com.mindbridge.exception.ForbiddenException;
import com.mindbridge.mapper.AlertQualityFeedbackMapper;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.AlertTransferLogMapper;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.mapper.ConversationSessionMapper;
import com.mindbridge.mapper.EmotionCheckinMapper;
import com.mindbridge.mapper.EmotionRiskEvaluationMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AlertService;
import com.mindbridge.service.CounselorAlertPushService;
import com.mindbridge.service.CommunicationService;
import com.mindbridge.service.risk.RiskIntentType;
import com.mindbridge.util.AESUtil;
import com.mindbridge.util.SensitiveDataMasker;
import com.mindbridge.vo.AlertEmotionContextVO;
import com.mindbridge.vo.AlertMessageVO;
import com.mindbridge.vo.AlertSessionVO;
import com.mindbridge.vo.AlertStatsVO;
import com.mindbridge.vo.AlertVO;
import com.mindbridge.vo.CounselorTransferTargetVO;
import com.mindbridge.vo.EmotionTrendPointVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 预警记录服务实现
 */
@Slf4j
@Service
public class AlertServiceImpl extends ServiceImpl<AlertRecordMapper, AlertRecord> implements AlertService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private ConversationSessionMapper conversationSessionMapper;

    @Autowired
    private ConversationMessageMapper conversationMessageMapper;

    @Autowired
    private SensitiveDataMasker sensitiveDataMasker;

    @Autowired
    private EmotionCheckinMapper emotionCheckinMapper;

    @Autowired
    private EmotionRiskEvaluationMapper emotionRiskEvaluationMapper;

    @Autowired
    private AlertQualityFeedbackMapper alertQualityFeedbackMapper;

    @Autowired
    private CounselorAlertPushService alertPushService;

    @Autowired
    private AlertTransferLogMapper alertTransferLogMapper;

    @Autowired
    private CommunicationService communicationService;

    /** 来访者编号匹配：U + 数字，如 U000123 */
    private static final Pattern USER_CODE_PATTERN = Pattern.compile("^U(\\d+)$", Pattern.CASE_INSENSITIVE);

    /** 风险等级排序权重 */
    private static final Map<String, Integer> RISK_WEIGHT = Map.of(
            "high", 0,
            "medium", 1,
            "low", 2
    );

    @Override
    public List<AlertVO> listAlerts(Long counselorId, String status, String riskLevel, String keyword) {
        LambdaQueryWrapper<AlertRecord> wrapper = new LambdaQueryWrapper<>();
        applyCounselorScope(wrapper, counselorId);
        if (status != null && !status.isBlank()) {
            wrapper.eq(AlertRecord::getStatus, status);
        }
        if (riskLevel != null && !riskLevel.isBlank()) {
            wrapper.eq(AlertRecord::getRiskLevel, riskLevel);
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            Matcher matcher = USER_CODE_PATTERN.matcher(kw);
            if (matcher.matches()) {
                // 按来访者编号筛选 -> 转成 userId 精确匹配
                wrapper.eq(AlertRecord::getUserId, Long.parseLong(matcher.group(1)));
            } else {
                // 按触发内容摘要模糊匹配
                wrapper.like(AlertRecord::getTriggerContent, kw);
            }
        }
        wrapper.orderByDesc(AlertRecord::getCreateTime);

        List<AlertRecord> records = this.list(wrapper);

        // 批量查询接警疏导师姓名
        Set<Long> counselorIds = records.stream()
                .map(AlertRecord::getAssignedCounselorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> counselorNameMap = new HashMap<>();
        if (!counselorIds.isEmpty()) {
            counselorNameMap = userMapper.selectBatchIds(counselorIds).stream()
                    .collect(Collectors.toMap(User::getUserId, this::displayName, (a, b) -> a));
        }

        Map<Long, String> finalCounselorNameMap = counselorNameMap;
        List<AlertVO> result = records.stream().map(r -> toVO(r, finalCounselorNameMap)).collect(Collectors.toList());

        // 按风险等级 high > medium > low 排序，同级按创建时间倒序（新预警在前）
        result.sort(Comparator
                .comparingInt((AlertVO vo) -> RISK_WEIGHT.getOrDefault(vo.getRiskLevel(), 9))
                .thenComparing(AlertVO::getCreateTime, Comparator.reverseOrder()));
        return result;
    }

    @Override
    public AlertStatsVO getStats(Long counselorId) {
        LambdaQueryWrapper<AlertRecord> wrapper = new LambdaQueryWrapper<>();
        applyCounselorScope(wrapper, counselorId);
        List<AlertRecord> all = this.list(wrapper);
        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.atTime(LocalTime.MAX);

        AlertStatsVO stats = new AlertStatsVO();
        stats.setPending(all.stream().filter(r -> "pending".equals(r.getStatus())).count());
        stats.setProcessing(all.stream().filter(r -> "processing".equals(r.getStatus())).count());
        stats.setClosed(all.stream().filter(r -> "closed".equals(r.getStatus())).count());
        stats.setHighRisk(all.stream().filter(r -> "high".equals(r.getRiskLevel())
                && ("pending".equals(r.getStatus()) || "processing".equals(r.getStatus()))).count());
        stats.setTodayNew(all.stream().filter(r -> r.getCreateTime() != null
                && !r.getCreateTime().isBefore(dayStart)
                && !r.getCreateTime().isAfter(dayEnd)).count());
        return stats;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void dispatchAlert(AlertRecord alert) {
        if (alert == null || alert.getId() == null) {
            return;
        }
        Long counselorId = alert.getAssignedCounselorId();
        if (counselorId == null && alert.getIssueType() != null && !alert.getIssueType().isBlank()) {
            ZoneId zoneId = ZoneId.of("Asia/Shanghai");
            LocalDate today = LocalDate.now(zoneId);
            LocalTime now = LocalTime.now(zoneId).withNano(0);
            Long matchedCounselorId = userMapper.selectBestMatchedCounselorId(
                    alert.getIssueType(), today.getDayOfWeek().getValue(), now);
            if (matchedCounselorId != null) {
                int updated = this.getBaseMapper()
                        .assignCounselorIfUnassigned(alert.getId(), matchedCounselorId);
                if (updated > 0) {
                    alert.setAssignedCounselorId(matchedCounselorId);
                    alert.setAssignedAt(LocalDateTime.now(zoneId));
                    counselorId = matchedCounselorId;
                } else {
                    AlertRecord current = this.getById(alert.getId());
                    if (current != null) {
                        counselorId = current.getAssignedCounselorId();
                    }
                }
            }
        }

        Long targetCounselorId = counselorId;
        runAfterCommit(() -> {
            if (targetCounselorId != null) {
                alertPushService.pushToCounselor(targetCounselorId, alert);
            } else {
                alertPushService.pushToPublicPool(alert);
            }
        });
        log.info("[预警分发] alertId={}, issueType={}, counselorId={}",
                alert.getId(), alert.getIssueType(), counselorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void releaseToPublicPool(Long alertId, Long expectedCounselorId, String reason) {
        if (alertId == null || expectedCounselorId == null) {
            return;
        }
        int updated = this.getBaseMapper()
                .releaseAssignmentIfUnchanged(alertId, expectedCounselorId);
        if (updated == 0) {
            return;
        }
        AlertRecord alert = this.getById(alertId);
        if (alert == null) {
            return;
        }
        alert.setAssignedCounselorId(null);
        alert.setAssignedAt(null);
        runAfterCommit(() -> alertPushService.pushToPublicPool(alert));
        log.warn("[预警分发] 已释放到公共池: alertId={}, previousCounselorId={}, reason={}",
                alertId, expectedCounselorId, reason);
    }

    @Override
    public List<CounselorTransferTargetVO> listTransferTargets(Long counselorId) {
        if (counselorId == null) {
            throw new RuntimeException("当前账号无效");
        }
        return userMapper.selectList(new LambdaQueryWrapper<User>()
                        .eq(User::getRole, "counselor")
                        .eq(User::getStatus, 1)
                        .ne(User::getUserId, counselorId)
                        .orderByAsc(User::getNickname)
                        .orderByAsc(User::getUserId))
                .stream()
                .map(user -> {
                    CounselorTransferTargetVO vo = new CounselorTransferTargetVO();
                    vo.setId(user.getUserId());
                    vo.setUsername(user.getUsername());
                    vo.setNickname(displayName(user));
                    vo.setSpecialties(parseSpecialties(user.getSpecialties()));
                    vo.setActiveAlertCount(this.count(new LambdaQueryWrapper<AlertRecord>()
                            .eq(AlertRecord::getAssignedCounselorId, user.getUserId())
                            .in(AlertRecord::getStatus, "pending", "processing")));
                    return vo;
                })
                .sorted(Comparator.comparingLong(CounselorTransferTargetVO::getActiveAlertCount)
                        .thenComparing(CounselorTransferTargetVO::getNickname, Comparator.nullsLast(String::compareTo)))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transferAlert(Long alertId, Long counselorId, CounselorTransferRequest request) {
        AlertRecord alert = this.getById(alertId);
        if (alert == null) {
            throw new RuntimeException("预警记录不存在");
        }
        if (!"processing".equals(alert.getStatus())) {
            throw new RuntimeException("仅处理中的案例可以转介给其他疏导师");
        }
        if (!Objects.equals(alert.getAssignedCounselorId(), counselorId)) {
            throw new RuntimeException("该案例未分配给你，无法转介");
        }
        User target = userMapper.selectById(request.getTargetCounselorId());
        if (target == null || !"counselor".equals(target.getRole())
                || !Integer.valueOf(1).equals(target.getStatus())) {
            throw new RuntimeException("目标疏导师不存在或已停用");
        }
        if (Objects.equals(target.getUserId(), counselorId)) {
            throw new RuntimeException("不能转介给自己");
        }
        int updated = this.getBaseMapper().transferAssignmentIfOwned(
                alertId, counselorId, target.getUserId());
        if (updated == 0) {
            throw new RuntimeException("案例状态已变化，请刷新后重试");
        }

        LocalDateTime now = LocalDateTime.now();
        alert.setAssignedCounselorId(target.getUserId());
        alert.setAssignedAt(now);
        alert.setStatus("processing");
        alert.setUpdateTime(now);

        AlertTransferLog transferLog = new AlertTransferLog();
        transferLog.setAlertId(alertId);
        transferLog.setFromCounselorId(counselorId);
        transferLog.setToCounselorId(target.getUserId());
        transferLog.setOperatorId(counselorId);
        transferLog.setReason(request.getReason().trim());
        transferLog.setCreateTime(now);
        alertTransferLogMapper.insert(transferLog);

        communicationService.pushSystemMessage(alertId,
                "你的案例已转介给另一位心理疏导师。\n\n转介说明：" + request.getReason().trim());
        runAfterCommit(() -> alertPushService.pushToCounselor(target.getUserId(), alert));
        log.info("[案例转介] alertId={}, fromCounselorId={}, toCounselorId={}",
                alertId, counselorId, target.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AlertVO claimAlert(Long alertId, Long counselorId) {
        User counselor = counselorId == null ? null : userMapper.selectById(counselorId);
        if (counselor == null || !"counselor".equals(counselor.getRole())
                || !Integer.valueOf(1).equals(counselor.getStatus())) {
            throw new RuntimeException("当前账号不是可接警的疏导师");
        }
        int updated = this.getBaseMapper().claimAlertIfAvailable(alertId, counselorId);
        if (updated == 0) {
            AlertRecord current = this.getById(alertId);
            if (current == null) {
                throw new RuntimeException("预警记录不存在");
            }
            if ("closed".equals(current.getStatus()) || "ignored".equals(current.getStatus())) {
                throw new RuntimeException("该预警已结案或已忽略，无法接警");
            }
            if (current.getAssignedCounselorId() != null
                    && !current.getAssignedCounselorId().equals(counselorId)) {
                throw new RuntimeException("该预警已定向分配给其他疏导师");
            }
            throw new RuntimeException("该预警当前状态不可接警");
        }
        AlertRecord record = this.getById(alertId);

        Map<Long, String> nameMap = counselor != null
                ? Map.of(counselorId, displayName(counselor))
                : Collections.emptyMap();
        log.info("疏导师接警: alertId={}, counselorId={}", alertId, counselorId);
        return toVO(record, nameMap);
    }

    @Override
    public AlertSessionVO getSessionDetail(Long alertId, Long requesterId, String requesterRole) {
        AlertRecord record = this.getById(alertId);
        if (record == null) {
            throw new RuntimeException("预警记录不存在");
        }
        requireSessionDetailAccess(record, requesterId, requesterRole);

        AlertSessionVO vo = new AlertSessionVO();
        vo.setAlertId(record.getId());
        vo.setUserCode(maskUserCode(record.getUserId()));
        vo.setSourceType(record.getSourceType());
        vo.setSourceLabel(sourceLabel(record.getSourceType()));
        vo.setRiskLevel(record.getRiskLevel());
        vo.setRiskScore(record.getRiskScore());
        vo.setIssueType(record.getIssueType());
        vo.setIssueConfidence(record.getIssueConfidence());
        vo.setClassificationSource(record.getClassificationSource());
        vo.setIntentCode(record.getIntentCode());
        vo.setIntentConfidence(record.getIntentConfidence());
        vo.setIntentSource(record.getIntentSource());
        vo.setStatus(record.getStatus());
        vo.setTriggerContent(sensitiveDataMasker.maskNullable(record.getTriggerContent()));
        vo.setRiskKeywords(record.getRiskKeywords());
        vo.setJudgeBasis(sensitiveDataMasker.maskNullable(record.getJudgeBasis()));
        vo.setCreateTime(record.getCreateTime());

        // 接警人姓名
        if (record.getAssignedCounselorId() != null) {
            User counselor = userMapper.selectById(record.getAssignedCounselorId());
            if (counselor != null) {
                vo.setCounselorName(displayName(counselor));
            }
        }

        AlertQualityFeedback qualityFeedback = alertQualityFeedbackMapper.selectOne(
                new LambdaQueryWrapper<AlertQualityFeedback>()
                        .eq(AlertQualityFeedback::getAlertId, record.getId())
                        .last("LIMIT 1"));
        if (qualityFeedback != null) {
            vo.setQualityFeedbackType(qualityFeedback.getFeedbackType());
            vo.setQualityFeedbackReason(qualityFeedback.getReason());
            vo.setQualityCorrectedIntent(qualityFeedback.getCorrectedIntent());
            vo.setQualityCorrectedRiskLevel(qualityFeedback.getCorrectedRiskLevel());
        }
        if ("emotion_checkin".equals(record.getSourceType())) {
            vo.setEmotionContext(buildEmotionContext(record.getSourceId()));
        }

        // 关联会话与消息（仅展示来访者编号，内容解密后进行文本脱敏）
        if (record.getSessionId() != null) {
            ConversationSession session = conversationSessionMapper.selectById(record.getSessionId());
            if (session != null) {
                vo.setSessionId(session.getId());
                vo.setSessionTitle(sensitiveDataMasker.maskNullable(session.getSessionTitle()));
                vo.setSessionStartTime(session.getStartTime());
            }

            List<ConversationMessage> messages = loadContextMessages(record);
            List<AlertMessageVO> msgVOs = messages.stream().map(m -> {
                AlertMessageVO mv = new AlertMessageVO();
                mv.setId(m.getId());
                mv.setRole(m.getRole());
                mv.setContent(sensitiveDataMasker.maskNullable(AESUtil.decrypt(m.getContent())));
                mv.setIsAlertTrigger(Boolean.TRUE.equals(m.getIsAlertTrigger()));
                mv.setCreateTime(m.getCreateTime());
                return mv;
            }).collect(Collectors.toList());
            vo.setMessages(msgVOs);
        } else {
            vo.setMessages(Collections.emptyList());
        }
        return vo;
    }

    /**
     * 仅允许管理员或该预警的接警疏导师查看完整上下文。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitQualityFeedback(Long alertId, Long counselorId,
                                      AlertQualityFeedbackRequest request) {
        AlertRecord record = this.getById(alertId);
        if (record == null) {
            throw new IllegalArgumentException("预警记录不存在");
        }
        if (!Objects.equals(record.getAssignedCounselorId(), counselorId)) {
            throw new ForbiddenException("仅接警疏导师可提交预警反馈");
        }
        String feedbackType = request.getFeedbackType() == null
                ? "" : request.getFeedbackType().trim();
        if (!"false_positive".equals(feedbackType) && !"confirmed".equals(feedbackType)) {
            throw new IllegalArgumentException("不支持的反馈类型");
        }
        AlertQualityFeedback feedback = alertQualityFeedbackMapper.selectOne(
                new LambdaQueryWrapper<AlertQualityFeedback>()
                        .eq(AlertQualityFeedback::getAlertId, alertId)
                        .last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now();
        if (feedback == null) {
            feedback = new AlertQualityFeedback();
            feedback.setAlertId(alertId);
            feedback.setCounselorId(counselorId);
            feedback.setCreateTime(now);
        }
        feedback.setFeedbackType(feedbackType);
        feedback.setCorrectedIntent(normalizeCorrectedIntent(request.getCorrectedIntent()));
        feedback.setCorrectedRiskLevel(normalizeCorrectedRiskLevel(request.getCorrectedRiskLevel()));
        feedback.setReason(request.getReason() == null ? null : request.getReason().trim());
        feedback.setUpdateTime(now);
        if (feedback.getId() == null) {
            alertQualityFeedbackMapper.insert(feedback);
        } else {
            alertQualityFeedbackMapper.updateById(feedback);
        }
    }
    private void requireSessionDetailAccess(AlertRecord record, Long requesterId, String requesterRole) {
        if ("admin".equalsIgnoreCase(requesterRole)) {
            return;
        }
        if ("counselor".equalsIgnoreCase(requesterRole)
                && requesterId != null
                && requesterId.equals(record.getAssignedCounselorId())) {
            return;
        }
        if ("pending".equals(record.getStatus()) && record.getAssignedCounselorId() == null) {
            throw new ForbiddenException("该预警尚未接警，请先接警后再查看脱敏会话");
        }
        throw new ForbiddenException("仅接警疏导师或管理员可查看该脱敏会话");
    }

    /**
     * 优先返回触发消息前后各 25 条消息；无触发消息时返回最近 50 条。
     */
    private List<ConversationMessage> loadContextMessages(AlertRecord record) {
        if (record.getSessionId() == null) {
            return Collections.emptyList();
        }

        Long triggerMessageId = record.getMessageId();
        if (triggerMessageId == null) {
            LambdaQueryWrapper<ConversationMessage> latestWrapper = new LambdaQueryWrapper<>();
            latestWrapper.eq(ConversationMessage::getSessionId, record.getSessionId())
                    .orderByDesc(ConversationMessage::getId)
                    .last("LIMIT 50");
            List<ConversationMessage> latest = new ArrayList<>(conversationMessageMapper.selectList(latestWrapper));
            Collections.reverse(latest);
            return latest;
        }

        LambdaQueryWrapper<ConversationMessage> beforeWrapper = new LambdaQueryWrapper<>();
        beforeWrapper.eq(ConversationMessage::getSessionId, record.getSessionId())
                .le(ConversationMessage::getId, triggerMessageId)
                .orderByDesc(ConversationMessage::getId)
                .last("LIMIT 25");
        List<ConversationMessage> before = new ArrayList<>(conversationMessageMapper.selectList(beforeWrapper));
        Collections.reverse(before);

        LambdaQueryWrapper<ConversationMessage> afterWrapper = new LambdaQueryWrapper<>();
        afterWrapper.eq(ConversationMessage::getSessionId, record.getSessionId())
                .gt(ConversationMessage::getId, triggerMessageId)
                .orderByAsc(ConversationMessage::getId)
                .last("LIMIT 25");
        before.addAll(conversationMessageMapper.selectList(afterWrapper));
        return before;
    }

    private AlertEmotionContextVO buildEmotionContext(Long checkinId) {
        if (checkinId == null) {
            return null;
        }
        EmotionCheckin checkin = emotionCheckinMapper.selectById(checkinId);
        if (checkin == null) {
            return null;
        }
        AlertEmotionContextVO context = new AlertEmotionContextVO();
        context.setCheckinId(checkin.getId());
        context.setCheckinDate(checkin.getCheckinDate());
        context.setEmotionType(checkin.getEmotionType());
        context.setIntensity(checkin.getIntensity());
        context.setTags(sensitiveDataMasker.maskNullable(checkin.getTags()));
        context.setDiaryText(sensitiveDataMasker.maskNullable(checkin.getDiaryText()));
        context.setCheckinTime(checkin.getCreateTime());

        EmotionRiskEvaluation evaluation = emotionRiskEvaluationMapper.selectOne(
                new LambdaQueryWrapper<EmotionRiskEvaluation>()
                        .eq(EmotionRiskEvaluation::getCheckinId, checkinId)
                        .orderByDesc(EmotionRiskEvaluation::getCreateTime)
                        .orderByDesc(EmotionRiskEvaluation::getId)
                        .last("LIMIT 1"));
        if (evaluation != null) {
            context.setRiskScore(evaluation.getRiskScore());
            context.setRiskReasons(splitLines(evaluation.getRiskReasons()));
        }

        context.setTrend(emotionCheckinMapper.selectList(new LambdaQueryWrapper<EmotionCheckin>()
                        .eq(EmotionCheckin::getUserId, checkin.getUserId())
                        .ge(EmotionCheckin::getCheckinDate, checkin.getCheckinDate().minusDays(6))
                        .le(EmotionCheckin::getCheckinDate, checkin.getCheckinDate())
                        .orderByAsc(EmotionCheckin::getCheckinDate))
                .stream().map(item -> {
                    EmotionTrendPointVO point = new EmotionTrendPointVO();
                    point.setDate(item.getCheckinDate());
                    point.setEmotionType(item.getEmotionType());
                    point.setIntensity(item.getIntensity());
                    return point;
                }).collect(Collectors.toList()));
        return context;
    }

    private List<String> splitLines(String value) {
        if (value == null || value.isBlank()) {
            return Collections.emptyList();
        }
        return java.util.Arrays.stream(value.split("\\n"))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .collect(Collectors.toList());
    }

    private String sourceLabel(String sourceType) {
        if ("emotion_checkin".equals(sourceType)) {
            return "情绪打卡";
        }
        if ("assessment".equals(sourceType)) {
            return "心理测评";
        }
        return "AI 对话";
    }
    /**
     * 组装脱敏列表项 VO
     */
    private AlertVO toVO(AlertRecord r, Map<Long, String> counselorNameMap) {
        AlertVO vo = new AlertVO();
        vo.setId(r.getId());
        vo.setUserCode(maskUserCode(r.getUserId()));
        vo.setSourceType(r.getSourceType());
        vo.setSourceLabel(sourceLabel(r.getSourceType()));
        vo.setRiskLevel(r.getRiskLevel());
        vo.setRiskScore(r.getRiskScore());
        vo.setIssueType(r.getIssueType());
        vo.setIssueConfidence(r.getIssueConfidence());
        vo.setClassificationSource(r.getClassificationSource());
        vo.setIntentCode(r.getIntentCode());
        vo.setIntentConfidence(r.getIntentConfidence());
        vo.setIntentSource(r.getIntentSource());
        vo.setStatus(r.getStatus());
        vo.setTriggerContent(sensitiveDataMasker.maskNullable(r.getTriggerContent()));
        vo.setRiskKeywords(r.getRiskKeywords());
        vo.setJudgeBasis(sensitiveDataMasker.maskNullable(r.getJudgeBasis()));
        vo.setPublicPool(r.getAssignedCounselorId() == null);
        vo.setCreateTime(r.getCreateTime());
        vo.setHandledAt(r.getHandledAt());
        if (r.getAssignedCounselorId() != null) {
            vo.setCounselorName(counselorNameMap.get(r.getAssignedCounselorId()));
        }
        return vo;
    }

    /**
     * 脱敏：仅展示来访者编号（如 U000123），不暴露真实姓名/手机号
     */
    private String maskUserCode(Long userId) {
        if (userId == null) {
            return "U------";
        }
        return "U" + String.format("%06d", userId);
    }

    /**
     * 优先展示昵称，其次用户名
     */
    private String displayName(User user) {
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname();
        }
        return user.getUsername();
    }

    private List<String> parseSpecialties(String value) {
        if (value == null || value.isBlank()) {
            return Collections.emptyList();
        }
        return java.util.Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }

    private void applyCounselorScope(LambdaQueryWrapper<AlertRecord> wrapper, Long counselorId) {
        if (counselorId != null) {
            wrapper.and(scope -> scope
                    .eq(AlertRecord::getAssignedCounselorId, counselorId)
                    .or()
                    .isNull(AlertRecord::getAssignedCounselorId));
        }
    }

    private String normalizeCorrectedIntent(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        RiskIntentType intent = RiskIntentType.normalize(value);
        if (intent == RiskIntentType.UNKNOWN) {
            throw new IllegalArgumentException("不支持的修正风险意图");
        }
        return intent.name();
    }

    private String normalizeCorrectedRiskLevel(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String level = value.trim().toLowerCase(Locale.ROOT);
        if (!List.of("high", "medium", "low", "none").contains(level)) {
            throw new IllegalArgumentException("不支持的修正风险等级");
        }
        return level;
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
