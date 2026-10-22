package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.EmotionCheckin;
import com.mindbridge.entity.EmotionRiskEvaluation;
import com.mindbridge.entity.SystemConfig;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.EmotionCheckinMapper;
import com.mindbridge.mapper.EmotionRiskEvaluationMapper;
import com.mindbridge.mapper.SystemConfigMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AlertService;
import com.mindbridge.service.EmotionRiskAssessmentService;
import com.mindbridge.service.RiskWordAnalyzer;
import com.mindbridge.util.SensitiveDataMasker;
import com.mindbridge.util.IssueTypeCatalog;
import com.mindbridge.vo.EmotionRiskAssessmentVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 情绪打卡规则判断、预警去重与状态升级。 */
@Slf4j
@Service
public class EmotionRiskAssessmentServiceImpl implements EmotionRiskAssessmentService {

    private static final int WINDOW_DAYS = 7;
    private static final Set<String> NEGATIVE_EMOTIONS = Set.of("sad", "anxious", "angry");
    private static final Set<String> OPEN_STATUSES = Set.of("pending", "processing");
    private static final Set<String> CLOSED_STATUSES = Set.of("closed", "ignored");

    private static final Map<String, String> EMOTION_LABELS = Map.of(
            "happy", "快乐",
            "calm", "平静",
            "sad", "难过",
            "anxious", "焦虑",
            "angry", "生气",
            "tired", "疲惫"
    );

    @Autowired
    private EmotionCheckinMapper checkinMapper;

    @Autowired
    private EmotionRiskEvaluationMapper evaluationMapper;

    @Autowired
    private AlertRecordMapper alertRecordMapper;

    @Autowired
    private RiskWordAnalyzer riskWordAnalyzer;

    @Autowired
    private SensitiveDataMasker sensitiveDataMasker;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private SystemConfigMapper systemConfigMapper;

    @Autowired
    private AlertService alertService;

    @Override
    @Transactional
    public EmotionRiskAssessmentVO evaluateAndRecord(EmotionCheckin checkin, Long userId) {
        // 串行化同一用户的判断与预警写入，避免并发打卡产生重复活动预警。
        userMapper.selectByIdForUpdate(userId);
        RiskThresholds thresholds = loadThresholds();
        List<EmotionCheckin> recent = checkinMapper.selectList(new LambdaQueryWrapper<EmotionCheckin>()
                .eq(EmotionCheckin::getUserId, userId)
                .ge(EmotionCheckin::getCheckinDate, checkin.getCheckinDate().minusDays(thresholds.windowDays() - 1L))
                .le(EmotionCheckin::getCheckinDate, checkin.getCheckinDate())
                .orderByAsc(EmotionCheckin::getCheckinDate));
        if (recent.stream().noneMatch(item -> Objects.equals(item.getId(), checkin.getId()))) {
            recent.add(checkin);
            recent.sort(Comparator.comparing(EmotionCheckin::getCheckinDate));
        }

        RiskWordAnalyzer.AnalysisResult textRisk = riskWordAnalyzer.analyze(
                joinText(checkin.getTags(), checkin.getDiaryText()));
        List<EmotionCheckin> negativeRecords = recent.stream()
                .filter(this::isNegative)
                .collect(Collectors.toList());
        int negativeDays = negativeRecords.size();
        double averageIntensity = negativeRecords.stream()
                .map(EmotionCheckin::getIntensity)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average().orElse(0);
        int consecutiveStrong = consecutiveDays(recent, checkin.getCheckinDate(), thresholds.strongIntensity());
        int consecutiveSevere = consecutiveDays(recent, checkin.getCheckinDate(), thresholds.severeIntensity());

        List<String> reasons = new ArrayList<>();
        String level = "none";
        int score = 0;

        if (RiskWordAnalyzer.HIGH.equals(textRisk.riskLevel())) {
            level = "high";
            score = Math.max(score, 95);
            reasons.add("日记或标签命中高风险表达：" + joinKeywords(textRisk.matchedKeywords()));
        } else if (consecutiveSevere >= thresholds.highConsecutiveSevere()) {
            level = "high";
            score = Math.max(score, 92);
            reasons.add("连续 " + consecutiveSevere + " 天出现负面情绪且强度达到 "
                    + thresholds.severeIntensity());
        } else if (negativeDays >= thresholds.highNegativeDays()
                && averageIntensity >= thresholds.highAverageIntensity()) {
            level = "high";
            score = Math.max(score, 90);
            reasons.add("最近 " + thresholds.windowDays() + " 天有 " + negativeDays
                    + " 天负面情绪，平均强度达到 "
                    + String.format(Locale.ROOT, "%.1f", averageIntensity));
        }

        if (!"high".equals(level)) {
            if (RiskWordAnalyzer.MEDIUM.equals(textRisk.riskLevel())) {
                level = "medium";
                score = Math.max(score, 68);
                reasons.add("日记或标签命中中风险表达：" + joinKeywords(textRisk.matchedKeywords()));
            }
            if (isNegative(checkin) && Objects.equals(checkin.getIntensity(), thresholds.mediumIntensity())) {
                level = "medium";
                score = Math.max(score, 70);
                reasons.add("当前负面情绪强度为 " + thresholds.mediumIntensity());
            }
            if (consecutiveStrong >= thresholds.mediumConsecutiveStrong()) {
                level = "medium";
                score = Math.max(score, 72);
                reasons.add("连续 " + consecutiveStrong + " 天出现负面情绪且强度不低于 "
                        + thresholds.strongIntensity());
            }
            if (negativeDays >= thresholds.mediumNegativeDays()) {
                level = "medium";
                score = Math.max(score, 65);
                reasons.add("最近 " + thresholds.windowDays() + " 天有 " + negativeDays + " 天出现负面情绪");
            }
        }

        if ("none".equals(level)) {
            if (RiskWordAnalyzer.LOW.equals(textRisk.riskLevel())) {
                level = "low";
                score = 35;
                reasons.add("日记或标签命中低风险提醒表达：" + joinKeywords(textRisk.matchedKeywords()));
            }
            if (isNegative(checkin) && Objects.equals(checkin.getIntensity(), thresholds.lowIntensity())) {
                level = "low";
                score = Math.max(score, 38);
                reasons.add("当前负面情绪强度达到 " + thresholds.lowIntensity());
            }
            if (negativeDays >= thresholds.lowNegativeDays()) {
                level = "low";
                score = Math.max(score, 35);
                reasons.add("最近 " + thresholds.windowDays() + " 天有 " + negativeDays + " 天出现负面情绪");
            }
        }

        if (reasons.isEmpty()) {
            reasons.add("当前情绪状态未达到预警阈值");
        }

        LocalDateTime now = LocalDateTime.now();
        EmotionRiskEvaluation evaluation = new EmotionRiskEvaluation();
        evaluation.setCheckinId(checkin.getId());
        evaluation.setUserId(userId);
        evaluation.setRiskLevel(level);
        evaluation.setRiskScore(score);
        evaluation.setRiskReasons(String.join("\n", reasons));
        evaluation.setRiskKeywords(joinKeywords(textRisk.matchedKeywords()));
        evaluation.setWindowDays(thresholds.windowDays());
        evaluation.setCreateTime(now);
        evaluationMapper.insert(evaluation);

        EmotionRiskAssessmentVO result = new EmotionRiskAssessmentVO();
        result.setAlertTriggered(!"none".equals(level));
        result.setRiskLevel(level);
        result.setRiskScore(score);
        result.setReasons(reasons);
        result.setRiskKeywords(textRisk.matchedKeywords());
        result.setUserMessage(userMessage(level));
        if (!"none".equals(level)) {
            AlertRecord alert = upsertAlert(userId, checkin, level, score, reasons,
                    textRisk.matchedKeywords(), now, thresholds.cooldownHours());
            result.setAlertId(alert == null ? null : alert.getId());
            result.setAlertCreated(alert != null && Objects.equals(alert.getCreateTime(), now));
        }
        log.info("[情绪风险] userId={}, checkinId={}, level={}, score={}, alertId={}",
                userId, checkin.getId(), level, score, result.getAlertId());
        return result;
    }

    @Override
    public EmotionRiskAssessmentVO getLatestAssessment(Long userId) {
        EmotionRiskEvaluation evaluation = evaluationMapper.selectOne(
                new LambdaQueryWrapper<EmotionRiskEvaluation>()
                        .eq(EmotionRiskEvaluation::getUserId, userId)
                        .orderByDesc(EmotionRiskEvaluation::getCreateTime)
                        .orderByDesc(EmotionRiskEvaluation::getId)
                        .last("LIMIT 1"));
        if (evaluation == null) {
            return null;
        }
        EmotionRiskAssessmentVO vo = new EmotionRiskAssessmentVO();
        vo.setAlertTriggered(!"none".equals(evaluation.getRiskLevel()));
        vo.setRiskLevel(evaluation.getRiskLevel());
        vo.setRiskScore(evaluation.getRiskScore());
        vo.setReasons(splitReasons(evaluation.getRiskReasons()));
        vo.setRiskKeywords(splitKeywords(evaluation.getRiskKeywords()));
        vo.setUserMessage(userMessage(evaluation.getRiskLevel()));
        return vo;
    }

    private AlertRecord upsertAlert(Long userId, EmotionCheckin checkin, String level, int score,
                                    List<String> reasons, List<String> keywords, LocalDateTime now,
                                    int cooldownHours) {
        AlertRecord active = alertRecordMapper.selectOne(new LambdaQueryWrapper<AlertRecord>()
                .eq(AlertRecord::getUserId, userId)
                .eq(AlertRecord::getSourceType, "emotion_checkin")
                .in(AlertRecord::getStatus, OPEN_STATUSES)
                .orderByDesc(AlertRecord::getCreateTime)
                .last("LIMIT 1"));
        String triggerContent = buildTriggerContent(checkin);
        String judgeBasis = String.join("；", reasons);
        String keywordText = joinKeywords(keywords);
        String issueType = IssueTypeCatalog.infer(triggerContent + " " + keywordText);

        if (active != null) {
            boolean escalated = riskWeight(level) > riskWeight(active.getRiskLevel());
            boolean issueTypeChanged = !Objects.equals(active.getIssueType(), issueType);
            if (riskWeight(level) >= riskWeight(active.getRiskLevel())) {
                active.setSourceId(checkin.getId());
                active.setRiskLevel(level);
                active.setRiskScore(Math.max(score, active.getRiskScore() == null ? 0 : active.getRiskScore()));
                active.setIssueType(issueType);
                active.setIssueConfidence(null);
                active.setClassificationSource("rule");
                active.setTriggerContent(sensitiveDataMasker.maskNullable(triggerContent));
                active.setRiskKeywords(keywordText);
                active.setJudgeBasis(sensitiveDataMasker.maskNullable(judgeBasis));
                active.setUpdateTime(now);
                alertRecordMapper.updateById(active);
                if (escalated || issueTypeChanged) {
                    alertService.dispatchAlert(active);
                }
            }
            return active;
        }

        boolean recentClosed = alertRecordMapper.selectCount(new LambdaQueryWrapper<AlertRecord>()
                .eq(AlertRecord::getUserId, userId)
                .eq(AlertRecord::getSourceType, "emotion_checkin")
                .in(AlertRecord::getStatus, CLOSED_STATUSES)
                .ge(AlertRecord::getUpdateTime, now.minusHours(cooldownHours))) > 0;
        if (recentClosed && !"high".equals(level)) {
            return null;
        }

        AlertRecord alert = new AlertRecord();
        alert.setUserId(userId);
        alert.setSourceType("emotion_checkin");
        alert.setSourceId(checkin.getId());
        alert.setRiskLevel(level);
        alert.setRiskScore(score);
        alert.setIssueType(issueType);
        alert.setIssueConfidence(null);
        alert.setClassificationSource("rule");
        alert.setStatus("pending");
        alert.setTriggerContent(sensitiveDataMasker.maskNullable(triggerContent));
        alert.setRiskKeywords(keywordText);
        alert.setJudgeBasis(sensitiveDataMasker.maskNullable(judgeBasis));
        alert.setCreateTime(now);
        alert.setUpdateTime(now);
        alertRecordMapper.insert(alert);
        alertService.dispatchAlert(alert);
        return alert;
    }

    private int consecutiveDays(List<EmotionCheckin> records, LocalDate currentDate, int minimumIntensity) {
        Map<LocalDate, EmotionCheckin> byDate = records.stream()
                .collect(Collectors.toMap(EmotionCheckin::getCheckinDate, Function.identity(), (a, b) -> b));
        LocalDate expected = currentDate;
        int count = 0;
        while (true) {
            EmotionCheckin item = byDate.get(expected);
            if (item == null || !isNegative(item)
                    || item.getIntensity() == null || item.getIntensity() < minimumIntensity) {
                break;
            }
            count++;
            expected = expected.minusDays(1);
        }
        return count;
    }

    private boolean isNegative(EmotionCheckin checkin) {
        String type = checkin.getEmotionType() == null ? "" : checkin.getEmotionType().trim().toLowerCase(Locale.ROOT);
        if (NEGATIVE_EMOTIONS.contains(type)) {
            return true;
        }
        return "tired".equals(type) && checkin.getIntensity() != null && checkin.getIntensity() >= 4;
    }

    private String buildTriggerContent(EmotionCheckin checkin) {
        String emotion = EMOTION_LABELS.getOrDefault(checkin.getEmotionType(), checkin.getEmotionType());
        String content = "情绪打卡：" + emotion + "，强度 " + checkin.getIntensity() + "/5";
        if (StringUtils.hasText(checkin.getTags())) {
            content += "；标签：" + checkin.getTags().trim();
        }
        return content;
    }

    private String joinText(String tags, String diaryText) {
        return Stream.of(tags, diaryText)
                .filter(StringUtils::hasText)
                .collect(Collectors.joining(" "));
    }

    private String joinKeywords(List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) {
            return null;
        }
        return keywords.stream().distinct().collect(Collectors.joining(","));
    }

    private List<String> splitReasons(String value) {
        if (!StringUtils.hasText(value)) {
            return Collections.emptyList();
        }
        return Stream.of(value.split("\\n"))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
    }

    private List<String> splitKeywords(String value) {
        if (!StringUtils.hasText(value)) {
            return Collections.emptyList();
        }
        return Stream.of(value.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
    }

    private int riskWeight(String level) {
        if ("high".equals(level)) {
            return 3;
        }
        if ("medium".equals(level)) {
            return 2;
        }
        if ("low".equals(level)) {
            return 1;
        }
        return 0;
    }

    private RiskThresholds loadThresholds() {
        List<String> keys = List.of(
                "emotion.alert.windowDays",
                "emotion.alert.high.severeIntensity",
                "emotion.alert.high.consecutiveSevere",
                "emotion.alert.high.negativeDays",
                "emotion.alert.high.avgIntensity",
                "emotion.alert.medium.intensity",
                "emotion.alert.medium.consecutiveStrong",
                "emotion.alert.medium.negativeDays",
                "emotion.alert.low.intensity",
                "emotion.alert.low.negativeDays",
                "emotion.alert.cooldownHours"
        );
        Map<String, String> values = systemConfigMapper.selectList(new LambdaQueryWrapper<SystemConfig>()
                        .in(SystemConfig::getConfigKey, keys))
                .stream().collect(Collectors.toMap(SystemConfig::getConfigKey,
                        item -> item.getConfigValue() == null ? "" : item.getConfigValue()));
        int windowDays = clamp(intValue(values, "emotion.alert.windowDays", WINDOW_DAYS), 3, 30);
        return new RiskThresholds(
                windowDays,
                clamp(intValue(values, "emotion.alert.high.severeIntensity", 5), 1, 5),
                clamp(intValue(values, "emotion.alert.high.consecutiveSevere", 2), 1, windowDays),
                clamp(intValue(values, "emotion.alert.high.negativeDays", 4), 1, windowDays),
                clamp(doubleValue(values, "emotion.alert.high.avgIntensity", 4.5), 1, 5),
                clamp(intValue(values, "emotion.alert.medium.intensity", 5), 1, 5),
                clamp(intValue(values, "emotion.alert.medium.consecutiveStrong", 2), 1, windowDays),
                clamp(intValue(values, "emotion.alert.medium.negativeDays", 4), 1, windowDays),
                clamp(intValue(values, "emotion.alert.low.intensity", 4), 1, 5),
                clamp(intValue(values, "emotion.alert.low.negativeDays", 3), 1, windowDays),
                clamp(intValue(values, "emotion.alert.cooldownHours", 24), 0, 168)
        );
    }

    private int intValue(Map<String, String> values, String key, int fallback) {
        try {
            return Integer.parseInt(values.getOrDefault(key, String.valueOf(fallback)).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private double doubleValue(Map<String, String> values, String key, double fallback) {
        try {
            return Double.parseDouble(values.getOrDefault(key, String.valueOf(fallback)).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private record RiskThresholds(
            int windowDays,
            int severeIntensity,
            int highConsecutiveSevere,
            int highNegativeDays,
            double highAverageIntensity,
            int mediumIntensity,
            int mediumConsecutiveStrong,
            int mediumNegativeDays,
            int lowIntensity,
            int lowNegativeDays,
            int cooldownHours
    ) {
        private int strongIntensity() {
            return 4;
        }
    }
    private String userMessage(String level) {
        return switch (level) {
            case "high" -> "系统已将你的状态列入高优先级关注，请优先联系专业援助或预约疏导师。";
            case "medium" -> "平台关注到你的连续情绪变化，建议尽快与心理疏导师沟通。";
            case "low" -> "平台会持续关注你的情绪变化，需要时可以预约心理疏导师。";
            default -> "打卡已记录，平台会继续关注你的情绪趋势。";
        };
    }
}
