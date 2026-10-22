package com.mindbridge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.config.DeepSeekProperties;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.entity.RiskIntentAssessment;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.mapper.RiskIntentAssessmentMapper;
import com.mindbridge.service.risk.DialogueIntentType;
import com.mindbridge.service.risk.RiskDecision;
import com.mindbridge.service.risk.RiskDecisionPolicy;
import com.mindbridge.service.risk.RiskIntentResult;
import com.mindbridge.service.risk.RiskIntentType;
import com.mindbridge.util.AESUtil;
import com.mindbridge.util.IssueTypeCatalog;
import com.mindbridge.util.SensitiveDataMasker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 用户 AI 对话风险意图监测服务。
 *
 * <p>每条用户消息都会执行规则和 AI 意图识别；同一会话在疏导师结案前只保留一条
 * 预警，并按最高风险更新。每条消息的识别结果都会写入评估表，便于复盘和调参。</p>
 */
@Slf4j
@Service
public class RiskMonitoringService {

    private static final int MAX_RISK_KEYWORDS_LENGTH = 500;
    private static final int MAX_REASON_LENGTH = 1000;
    private static final int MAX_EVIDENCE_LENGTH = 500;

    @Autowired
    private RiskWordAnalyzer riskWordAnalyzer;

    @Autowired
    private AlertRecordMapper alertRecordMapper;

    @Autowired
    private ConversationMessageMapper conversationMessageMapper;

    @Autowired
    private RiskIntentAssessmentMapper riskIntentAssessmentMapper;

    @Autowired
    private RiskClassificationService riskClassificationService;

    @Autowired
    private RiskDecisionPolicy riskDecisionPolicy;

    @Autowired
    private AlertService alertService;

    @Autowired
    private SensitiveDataMasker sensitiveDataMasker;

    @Autowired
    private DeepSeekProperties deepSeekProperties;

    @Value("${risk.intent.shadow-mode:false}")
    private boolean shadowMode;

    /**
     * 分析当前用户消息并创建或更新预警。
     *
     * @param userId         来访者用户 ID
     * @param sessionId      当前会话 ID
     * @param messageId      当前已保存的用户消息 ID
     * @param currentContent 当前用户消息明文
     */
    @Transactional(rollbackFor = Exception.class)
    public RiskDecision evaluateAndRecord(Long userId, Long sessionId, Long messageId, String currentContent) {
        long startedAt = System.currentTimeMillis();

        RiskWordAnalyzer.AnalysisResult rule = riskWordAnalyzer.analyze(currentContent);
        String contextLevel = findContextRiskLevel(sessionId, messageId);
        RiskIntentResult ai = riskClassificationService.classify(
                currentContent, loadRecentContext(sessionId, messageId));
        RiskDecision suggestedDecision = riskDecisionPolicy.decide(rule, ai, contextLevel);
        RiskDecision decision = shadowMode
                ? riskDecisionPolicy.decideRulesOnly(rule, contextLevel)
                : suggestedDecision;

        String issueType = shadowMode
                ? IssueTypeCatalog.infer(currentContent + " " + String.join(" ", rule.matchedKeywords()))
                : resolveIssueType(ai, currentContent, rule.matchedKeywords());
        String maskedContent = sensitiveDataMasker.maskNullable(currentContent);
        AlertRecord alert = null;

        if (decision.alertRequired()) {
            issueType = enforceCriticalIssueType(issueType, decision);
            AlertRecord existing = findActiveAlert(sessionId);
            if (existing == null) {
                alert = createAlert(userId, sessionId, messageId, decision, rule, ai,
                        issueType, maskedContent);
                log.info("[风险监测] 已创建会话预警: sessionId={}, level={}, intent={}",
                        sessionId, decision.riskLevel(), decision.riskIntent());
            } else {
                alert = updateActiveAlert(existing, messageId, decision, rule, ai,
                        issueType, maskedContent);
                log.info("[风险监测] 已处理会话预警: sessionId={}, alertId={}, level={}, intent={}",
                        sessionId, existing.getId(), existing.getRiskLevel(), existing.getIntentCode());
            }
            markTriggerMessage(messageId);
        } else {
            log.debug("[风险监测] 未创建预警: sessionId={}, intent={}, reason={}",
                    sessionId, decision.riskIntent(), decision.reasoning());
        }

        saveAssessment(userId, sessionId, messageId, rule, ai, decision,
                shadowMode ? suggestedDecision : null, issueType, alert,
                System.currentTimeMillis() - startedAt);
        return decision;
    }

    private AlertRecord createAlert(Long userId, Long sessionId, Long messageId,
                                    RiskDecision decision,
                                    RiskWordAnalyzer.AnalysisResult rule,
                                    RiskIntentResult ai,
                                    String issueType,
                                    String maskedContent) {
        LocalDateTime now = LocalDateTime.now();
        AlertRecord record = new AlertRecord();
        record.setUserId(userId);
        record.setSessionId(sessionId);
        record.setMessageId(messageId);
        record.setSourceType("chat");
        record.setSourceId(messageId);
        record.setRiskLevel(decision.riskLevel());
        record.setRiskScore(decision.riskScore());
        record.setIssueType(issueType);
        record.setIssueConfidence(ai != null && ai.available() && usesAi(decision) ? ai.confidence() : null);
        record.setClassificationSource(classificationSource(ai, decision));
        record.setIntentCode(decision.riskIntent().name());
        record.setIntentConfidence(ai != null && ai.available() && usesAi(decision) ? ai.confidence() : null);
        record.setIntentSource(decision.decisionSource());
        record.setPeakMessageId(messageId);
        record.setStatus("pending");
        record.setTriggerContent(maskedContent);
        record.setRiskKeywords(joinKeywords(rule.matchedKeywords()));
        record.setJudgeBasis(buildJudgeBasis(decision, rule, ai));
        record.setCreateTime(now);
        record.setUpdateTime(now);
        alertRecordMapper.insert(record);
        alertService.dispatchAlert(record);
        return record;
    }

    private AlertRecord updateActiveAlert(AlertRecord existing, Long messageId,
                                          RiskDecision decision,
                                          RiskWordAnalyzer.AnalysisResult rule,
                                          RiskIntentResult ai,
                                          String issueType,
                                          String maskedContent) {
        String originalLevel = existing.getRiskLevel();
        String finalLevel = RiskWordAnalyzer.higherRiskLevel(originalLevel, decision.riskLevel());
        int finalScore = Math.max(valueOrZero(existing.getRiskScore()), decision.riskScore());
        boolean upgraded = RiskWordAnalyzer.riskWeight(finalLevel)
                > RiskWordAnalyzer.riskWeight(originalLevel)
                || finalScore > valueOrZero(existing.getRiskScore());
        boolean intentChanged = !Objects.equals(existing.getIntentCode(),
                decision.riskIntent() == null ? null : decision.riskIntent().name());
        boolean shouldReplaceEvidence = upgraded || existing.getMessageId() == null;

        existing.setRiskLevel(finalLevel);
        existing.setRiskScore(finalScore);

        // 只有更强或同等分值的证据才能替换触发消息，避免高危证据被后续低风险消息覆盖。
        if (shouldReplaceEvidence) {
            clearPreviousTrigger(existing.getMessageId(), messageId);
            existing.setMessageId(messageId);
            existing.setSourceId(messageId);
            existing.setPeakMessageId(messageId);
            existing.setTriggerContent(maskedContent);
            existing.setRiskKeywords(joinKeywords(rule.matchedKeywords()));
            existing.setJudgeBasis(buildJudgeBasis(decision, rule, ai));
            existing.setIssueConfidence(ai != null && ai.available() && usesAi(decision) ? ai.confidence() : null);
            existing.setClassificationSource(classificationSource(ai, decision));
            existing.setIntentConfidence(ai != null && ai.available() && usesAi(decision) ? ai.confidence() : null);
            existing.setIntentCode(decision.riskIntent().name());
            existing.setIntentSource(decision.decisionSource());
            existing.setIssueType(issueType);
        } else if (existing.getIntentCode() == null) {
            existing.setIntentCode(decision.riskIntent().name());
            existing.setIntentConfidence(ai != null && ai.available() && usesAi(decision) ? ai.confidence() : null);
            existing.setIntentSource(decision.decisionSource());
            existing.setPeakMessageId(existing.getMessageId());
        }

        if (RiskWordAnalyzer.HIGH.equals(existing.getRiskLevel())
                && IssueTypeCatalog.CRISIS.equals(existing.getIssueType())) {
            existing.setIssueType(IssueTypeCatalog.CRISIS);
        }

        existing.setUpdateTime(LocalDateTime.now());
        alertRecordMapper.updateById(existing);
        if (upgraded || intentChanged) {
            alertService.dispatchAlert(existing);
        }
        return existing;
    }

    private void saveAssessment(Long userId, Long sessionId, Long messageId,
                                RiskWordAnalyzer.AnalysisResult rule,
                                RiskIntentResult ai,
                                RiskDecision decision,
                                RiskDecision shadowDecision,
                                String issueType,
                                AlertRecord alert,
                                long latencyMs) {
        RiskIntentAssessment assessment = new RiskIntentAssessment();
        assessment.setUserId(userId);
        assessment.setSessionId(sessionId);
        assessment.setMessageId(messageId);
        assessment.setDialogueIntent((ai != null && ai.available()
                ? ai.dialogueIntent() : DialogueIntentType.UNKNOWN).name());
        assessment.setRiskIntent(decision.riskIntent() == null
                ? RiskIntentType.UNKNOWN.name() : decision.riskIntent().name());
        assessment.setRiskLevel(decision.riskLevel());
        assessment.setRiskScore(decision.riskScore());
        assessment.setConfidence(ai != null && ai.available() ? ai.confidence() : null);
        assessment.setSubject(ai != null && ai.available() ? ai.safeSubject() : rule.subjectHint());
        assessment.setTemporality(ai != null && ai.available() ? ai.safeTemporality() : rule.temporality());
        assessment.setAssertion(ai != null && ai.available() ? ai.safeAssertion() : rule.assertion());
        assessment.setImmediacy(ai != null && ai.available() ? ai.safeImmediacy() : rule.immediacy());
        assessment.setIssueType(issueType);
        assessment.setDecision(decision.assessmentDecision());
        assessment.setAlertId(alert == null ? null : alert.getId());
        assessment.setEvidenceRedacted(truncate(buildEvidence(rule, ai), MAX_EVIDENCE_LENGTH));
        assessment.setReasonSummary(truncate(decision.reasoning(), MAX_REASON_LENGTH));
        assessment.setDecisionSource(decision.decisionSource());
        assessment.setShadowMode(shadowMode);
        if (shadowDecision != null) {
            assessment.setShadowDecision(shadowDecision.assessmentDecision());
            assessment.setShadowRiskIntent(shadowDecision.riskIntent() == null
                    ? RiskIntentType.UNKNOWN.name() : shadowDecision.riskIntent().name());
            assessment.setShadowRiskLevel(shadowDecision.riskLevel());
            assessment.setShadowRiskScore(shadowDecision.riskScore());
            assessment.setShadowDecisionSource(shadowDecision.decisionSource());
            assessment.setShadowReasonSummary(truncate(shadowDecision.reasoning(), MAX_REASON_LENGTH));
        }
        assessment.setModelName(ai != null && ai.available() ? deepSeekProperties.getModel() : null);
        assessment.setPromptVersion(ai != null && ai.available()
                ? RiskClassificationService.PROMPT_VERSION : null);
        assessment.setLatencyMs(latencyMs);
        riskIntentAssessmentMapper.insert(assessment);
    }

    private AlertRecord findActiveAlert(Long sessionId) {
        LambdaQueryWrapper<AlertRecord> wrapper = new LambdaQueryWrapper<AlertRecord>()
                .eq(AlertRecord::getSessionId, sessionId)
                .notIn(AlertRecord::getStatus, "closed", "ignored")
                .orderByDesc(AlertRecord::getCreateTime);
        List<AlertRecord> activeAlerts = alertRecordMapper.selectList(wrapper);
        return activeAlerts.isEmpty() ? null : activeAlerts.get(0);
    }

    /**
     * 获取此前用户消息中的最高规则风险等级。当前消息不参与。
     */
    private String findContextRiskLevel(Long sessionId, Long currentMessageId) {
        LambdaQueryWrapper<ConversationMessage> wrapper = new LambdaQueryWrapper<ConversationMessage>()
                .eq(ConversationMessage::getSessionId, sessionId)
                .eq(ConversationMessage::getRole, "user")
                .orderByAsc(ConversationMessage::getCreateTime);
        if (currentMessageId != null) {
            wrapper.ne(ConversationMessage::getId, currentMessageId);
        }

        String contextLevel = null;
        List<ConversationMessage> messages = conversationMessageMapper.selectList(wrapper);
        if (messages == null) {
            return null;
        }
        for (ConversationMessage message : messages) {
            String plainContent = AESUtil.decrypt(message.getContent());
            RiskWordAnalyzer.AnalysisResult result = riskWordAnalyzer.analyze(
                    plainContent != null ? plainContent : message.getContent());
            if (result.triggered() && !result.negatedOnly()) {
                contextLevel = RiskWordAnalyzer.higherRiskLevel(contextLevel, result.riskLevel());
            }
        }
        return contextLevel;
    }

    private String loadRecentContext(Long sessionId, Long currentMessageId) {
        LambdaQueryWrapper<ConversationMessage> wrapper = new LambdaQueryWrapper<ConversationMessage>()
                .eq(ConversationMessage::getSessionId, sessionId)
                .orderByDesc(ConversationMessage::getCreateTime)
                .last("LIMIT 10");
        if (currentMessageId != null) {
            wrapper.ne(ConversationMessage::getId, currentMessageId);
        }
        List<ConversationMessage> messages = conversationMessageMapper.selectList(wrapper);
        if (messages == null || messages.isEmpty()) {
            return "";
        }
        List<String> lines = messages.stream()
                .map(message -> {
                    String plainContent = AESUtil.decrypt(message.getContent());
                    String value = plainContent != null ? plainContent : message.getContent();
                    String role = "assistant".equals(message.getRole()) ? "AI" : "用户";
                    return role + "：" + sensitiveDataMasker.maskNullable(value);
                })
                .collect(Collectors.toCollection(ArrayList::new));
        Collections.reverse(lines);
        return String.join("\n", lines);
    }

    private String resolveIssueType(RiskIntentResult ai, String content, List<String> keywords) {
        String candidate = ai != null && ai.available() ? ai.issueType() : null;
        return IssueTypeCatalog.resolve(candidate, content + " " + String.join(" ", keywords));
    }

    private String enforceCriticalIssueType(String issueType, RiskDecision decision) {
        if (RiskWordAnalyzer.HIGH.equals(decision.riskLevel())
                && (decision.riskIntent() == RiskIntentType.SUICIDAL_IDEATION
                || decision.riskIntent() == RiskIntentType.SUICIDAL_PLAN
                || decision.riskIntent() == RiskIntentType.SUICIDAL_ATTEMPT
                || decision.riskIntent() == RiskIntentType.SELF_HARM
                || decision.riskIntent() == RiskIntentType.ACUTE_DANGER
                || decision.riskIntent() == RiskIntentType.HARM_OTHERS)) {
            return IssueTypeCatalog.CRISIS;
        }
        return issueType;
    }

    private String classificationSource(RiskIntentResult ai, RiskDecision decision) {
        return ai != null && ai.available() && ai.issueType() != null && usesAi(decision)
                ? "ai" : "rule";
    }

    private boolean usesAi(RiskDecision decision) {
        return decision != null && decision.decisionSource() != null
                && decision.decisionSource().contains("ai");
    }

    private String buildJudgeBasis(RiskDecision decision,
                                   RiskWordAnalyzer.AnalysisResult rule,
                                   RiskIntentResult ai) {
        StringBuilder basis = new StringBuilder();
        RiskIntentType intent = decision.riskIntent() == null
                ? RiskIntentType.UNKNOWN : decision.riskIntent();
        basis.append("风险意图：").append(intent.label())
                .append("；风险等级：").append(levelLabel(decision.riskLevel()))
                .append("；判断来源：").append(sourceLabel(decision.decisionSource()));

        String evidence = buildEvidence(rule, ai);
        if (!evidence.isBlank()) {
            basis.append("；证据：").append(evidence);
        }
        if (ai != null && ai.available() && ai.reason() != null && !ai.reason().isBlank()) {
            basis.append("；AI 说明：").append(sensitiveDataMasker.maskNullable(ai.reason()));
        }
        basis.append("。").append(decision.reasoning());
        return truncate(basis.toString(), MAX_REASON_LENGTH);
    }

    private String buildEvidence(RiskWordAnalyzer.AnalysisResult rule, RiskIntentResult ai) {
        List<String> values = ai != null && ai.available() && !ai.evidence().isEmpty()
                ? ai.evidence() : rule.matchedKeywords();
        String evidence = String.join("、", values);
        return sensitiveDataMasker.maskNullable(truncate(evidence, 200));
    }

    private String joinKeywords(List<String> keywords) {
        return truncate(String.join(",", keywords), MAX_RISK_KEYWORDS_LENGTH);
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private String sourceLabel(String source) {
        if ("rule+ai".equals(source)) {
            return "规则 + AI";
        }
        if ("ai".equals(source)) {
            return "AI";
        }
        return "规则";
    }

    private String levelLabel(String level) {
        if (RiskWordAnalyzer.HIGH.equals(level)) {
            return "高";
        }
        if (RiskWordAnalyzer.MEDIUM.equals(level)) {
            return "中";
        }
        if (RiskWordAnalyzer.LOW.equals(level)) {
            return "低";
        }
        return "无";
    }

    private void clearPreviousTrigger(Long previousMessageId, Long currentMessageId) {
        if (previousMessageId == null || Objects.equals(previousMessageId, currentMessageId)) {
            return;
        }
        ConversationMessage previous = new ConversationMessage();
        previous.setId(previousMessageId);
        previous.setIsAlertTrigger(false);
        conversationMessageMapper.updateById(previous);
    }

    private void markTriggerMessage(Long messageId) {
        if (messageId == null) {
            return;
        }
        ConversationMessage current = new ConversationMessage();
        current.setId(messageId);
        current.setIsAlertTrigger(true);
        conversationMessageMapper.updateById(current);
    }
}
