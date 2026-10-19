package com.mindbridge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.ConversationMessage;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.ConversationMessageMapper;
import com.mindbridge.util.AESUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 用户 AI 对话风险监测服务。
 *
 * <p>每条用户消息都会基于完整用户消息历史进行判断；同一会话在疏导师结案前
 * 只保留一条预警，并按最高风险等级更新。</p>
 */
@Slf4j
@Service
public class RiskMonitoringService {

    private static final int MAX_RISK_KEYWORDS_LENGTH = 500;

    @Autowired
    private RiskWordAnalyzer riskWordAnalyzer;

    @Autowired
    private AlertRecordMapper alertRecordMapper;

    @Autowired
    private ConversationMessageMapper conversationMessageMapper;

    /**
     * 分析当前用户消息并创建或更新预警。
     *
     * @param userId         来访者用户 ID
     * @param sessionId      当前会话 ID
     * @param messageId      当前已保存的用户消息 ID
     * @param currentContent 当前用户消息明文
     */
    @Transactional(rollbackFor = Exception.class)
    public void evaluateAndRecord(Long userId, Long sessionId, Long messageId, String currentContent) {
        RiskWordAnalyzer.AnalysisResult current = riskWordAnalyzer.analyze(currentContent);
        if (!current.triggered()) {
            return;
        }

        String contextLevel = findContextRiskLevel(sessionId, messageId);
        String assessedLevel = current.riskLevel();
        boolean promotedByContext = false;

        // 纯否定表达固定为低风险；其他当前消息可结合完整用户历史提升等级。
        if (!current.negatedOnly() && RiskWordAnalyzer.riskWeight(contextLevel) > RiskWordAnalyzer.riskWeight(assessedLevel)) {
            assessedLevel = contextLevel;
            promotedByContext = true;
        }

        AlertRecord existing = findActiveAlert(sessionId);
        String finalLevel = assessedLevel;
        if (existing != null) {
            finalLevel = RiskWordAnalyzer.higherRiskLevel(existing.getRiskLevel(), assessedLevel);
            updateAlert(existing, finalLevel, messageId, current, currentContent,
                    contextLevel, promotedByContext);
            log.info("[风险监测] 已更新会话预警: sessionId={}, alertId={}, level={}",
                    sessionId, existing.getId(), finalLevel);
        } else {
            createAlert(userId, sessionId, messageId, finalLevel, current, currentContent,
                    contextLevel, promotedByContext);
            log.info("[风险监测] 已创建会话预警: sessionId={}, level={}", sessionId, finalLevel);
        }

        markTriggerMessage(messageId);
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
     * 获取此前用户消息中的最高风险等级。当前消息不参与，由调用方单独分析。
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
        for (ConversationMessage message : conversationMessageMapper.selectList(wrapper)) {
            String plainContent = AESUtil.decrypt(message.getContent());
            RiskWordAnalyzer.AnalysisResult result = riskWordAnalyzer.analyze(
                    plainContent != null ? plainContent : message.getContent());
            if (result.triggered() && !result.negatedOnly()) {
                contextLevel = RiskWordAnalyzer.higherRiskLevel(contextLevel, result.riskLevel());
            }
        }
        return contextLevel;
    }

    private void createAlert(Long userId, Long sessionId, Long messageId, String finalLevel,
                             RiskWordAnalyzer.AnalysisResult current, String currentContent,
                             String contextLevel, boolean promotedByContext) {
        LocalDateTime now = LocalDateTime.now();
        AlertRecord record = new AlertRecord();
        record.setUserId(userId);
        record.setSessionId(sessionId);
        record.setMessageId(messageId);
        record.setSourceType("chat");
        record.setSourceId(messageId);
        record.setRiskLevel(finalLevel);
        record.setRiskScore(scoreForLevel(finalLevel));
        record.setStatus("pending");
        record.setTriggerContent(currentContent);
        record.setRiskKeywords(joinKeywords(current.matchedKeywords()));
        record.setJudgeBasis(buildJudgeBasis(current, finalLevel, contextLevel,
                promotedByContext, null));
        record.setCreateTime(now);
        record.setUpdateTime(now);
        alertRecordMapper.insert(record);
    }

    private void updateAlert(AlertRecord existing, String finalLevel, Long messageId,
                             RiskWordAnalyzer.AnalysisResult current, String currentContent,
                             String contextLevel, boolean promotedByContext) {
        clearPreviousTrigger(existing.getMessageId(), messageId);
        String originalLevel = existing.getRiskLevel();

        existing.setMessageId(messageId);
        existing.setSourceType("chat");
        existing.setSourceId(messageId);
        existing.setRiskLevel(finalLevel);
        existing.setRiskScore(scoreForLevel(finalLevel));
        existing.setTriggerContent(currentContent);
        existing.setRiskKeywords(joinKeywords(current.matchedKeywords()));
        existing.setJudgeBasis(buildJudgeBasis(current, finalLevel, contextLevel,
                promotedByContext, originalLevel));
        existing.setUpdateTime(LocalDateTime.now());
        alertRecordMapper.updateById(existing);
    }

    private int scoreForLevel(String level) {
        if (RiskWordAnalyzer.HIGH.equals(level)) {
            return 95;
        }
        if (RiskWordAnalyzer.MEDIUM.equals(level)) {
            return 65;
        }
        if (RiskWordAnalyzer.LOW.equals(level)) {
            return 35;
        }
        return 0;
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

    private String buildJudgeBasis(RiskWordAnalyzer.AnalysisResult current, String finalLevel,
                                   String contextLevel, boolean promotedByContext,
                                   String originalLevel) {
        String keywordText = String.join("、", current.matchedKeywords());
        if (current.negatedOnly()) {
            return "命中否定性风险表达「" + keywordText
                    + "」，综合完整用户对话判断为低风险，建议人工确认。";
        }
        if (promotedByContext
                && RiskWordAnalyzer.riskWeight(finalLevel) > RiskWordAnalyzer.riskWeight(current.riskLevel())) {
            return "当前消息命中「" + keywordText + "」为" + levelLabel(current.riskLevel())
                    + "；结合完整会话历史出现的" + levelLabel(contextLevel)
                    + "风险表达，综合判断提升为" + levelLabel(finalLevel) + "。";
        }
        if (originalLevel != null
                && RiskWordAnalyzer.riskWeight(originalLevel) > RiskWordAnalyzer.riskWeight(current.riskLevel())) {
            return "当前消息命中「" + keywordText + "」为" + levelLabel(current.riskLevel())
                    + "；该会话未结案预警保持原有" + levelLabel(originalLevel) + "，不进行降级。";
        }
        return "命中「" + keywordText + "」，综合完整用户对话判断为"
                + levelLabel(finalLevel) + "风险。";
    }

    private String joinKeywords(List<String> keywords) {
        String value = String.join(",", keywords);
        return value.length() <= MAX_RISK_KEYWORDS_LENGTH
                ? value : value.substring(0, MAX_RISK_KEYWORDS_LENGTH);
    }

    private String levelLabel(String level) {
        if (RiskWordAnalyzer.HIGH.equals(level)) {
            return "高";
        }
        if (RiskWordAnalyzer.MEDIUM.equals(level)) {
            return "中";
        }
        return "低";
    }
}
