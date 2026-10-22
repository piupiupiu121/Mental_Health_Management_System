package com.mindbridge.service.risk;

import com.mindbridge.service.RiskWordAnalyzer;

import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 把规则信号、大模型意图和历史上下文融合成可执行的风险决策。
 *
 * <p>高风险规则是安全底线，不允许被大模型降级；大模型可以补足关键词
 * 无法覆盖的隐晦表达，但必须经过置信度阈值和主体校验。</p>
 */
@Component
public class RiskDecisionPolicy {

    private static final double HIGH_CONFIDENCE = 0.70;
    private static final double MEDIUM_CONFIDENCE = 0.65;
    private static final double LOW_CONFIDENCE = 0.55;
    private static final double SUPPRESS_RULE_CONFIDENCE = 0.80;
    private static final double THIRD_PARTY_CONFIDENCE = 0.70;

    public RiskDecision decide(RiskWordAnalyzer.AnalysisResult rule,
                               RiskIntentResult ai,
                               String contextLevel) {
        RiskWordAnalyzer.AnalysisResult safeRule = rule == null
                ? RiskWordAnalyzer.AnalysisResult.none() : rule;
        RiskIntentResult safeAi = ai == null ? RiskIntentResult.unavailable() : ai;

        if (safeRule.negatedOnly() && (!safeAi.available() || !safeAi.hasRisk())) {
            return RiskDecision.ignore("当前为否定性风险表达，未发现明确危险意图。");
        }

        if (safeAi.available() && !safeRule.hardCritical() && isThirdPartyRisk(safeAi)) {
            return new RiskDecision(false, "none", 0, RiskIntentType.THIRD_PARTY_RISK,
                    "ai", true, "识别为第三方风险，不创建用户本人的高危预警。");
        }

        if ("other".equals(safeRule.subjectHint()) && safeRule.triggered()
                && !safeRule.hardCritical() && !safeAi.available()) {
            return new RiskDecision(false, "none", 0, RiskIntentType.THIRD_PARTY_RISK,
                    "rule", true, "规则提示可能存在第三方风险，AI 不可用时不创建本人高危预警。");
        }

        if (safeRule.hardCritical()) {
            return highRiskDecision(safeAi, inferRuleIntent(safeRule),
                    "rule+ai", "规则命中当前第一人称高危表达。");
        }

        if (safeAi.available() && !safeAi.hasRisk()
                && safeAi.confidence() >= SUPPRESS_RULE_CONFIDENCE
                && safeRule.triggered() && !safeRule.hardCritical()) {
            return RiskDecision.ignore("规则命中但 AI 结合上下文判断为非风险表达。");
        }

        if (safeAi.available() && safeAi.hasRisk()) {
            return decideByAi(safeAi, safeRule, contextLevel);
        }

        if (safeRule.triggered() && safeRule.riskLevel() != null) {
            RiskDecision ruleDecision = byLevel(safeRule.riskLevel(), "rule",
                    RiskIntentType.fromLegacy(safeRule.riskLevel(), null),
                    "规则命中风险表达，AI 结果不可用或未确认风险。");
            return escalateByContext(ruleDecision, contextLevel);
        }

        return RiskDecision.ignore("未识别到需要预警的风险意图。");
    }

    /**
     * 影子模式下的实际执行决策：只采用规则结果，大模型结果仅记录、不参与分发。
     */
    public RiskDecision decideRulesOnly(RiskWordAnalyzer.AnalysisResult rule, String contextLevel) {
        RiskWordAnalyzer.AnalysisResult safeRule = rule == null
                ? RiskWordAnalyzer.AnalysisResult.none() : rule;
        if (!safeRule.triggered() || safeRule.negatedOnly()) {
            return RiskDecision.ignore("影子模式：规则未命中，不改变现有预警行为。");
        }
        if ("other".equals(safeRule.subjectHint()) && !safeRule.hardCritical()) {
            return new RiskDecision(false, "none", 0, RiskIntentType.THIRD_PARTY_RISK,
                    "rule", true, "影子模式：规则提示为第三方风险，不创建本人预警。");
        }
        RiskIntentType intent = inferRuleIntent(safeRule);
        if (safeRule.hardCritical()) {
            return new RiskDecision(true, "high", 90, intent, "rule", true,
                    "影子模式：规则命中当前第一人称高危表达。");
        }
        RiskDecision decision = byLevel(safeRule.riskLevel(), "rule", intent,
                "影子模式：使用规则风险等级作为实际预警依据。");
        return escalateByContext(decision, contextLevel);
    }

    private RiskDecision decideByAi(RiskIntentResult ai,
                                   RiskWordAnalyzer.AnalysisResult rule,
                                   String contextLevel) {
        RiskIntentType intent = ai.riskIntent() == null
                ? RiskIntentType.fromLegacy(ai.riskLevel(), ai.issueType())
                : ai.riskIntent();

        if (intent == RiskIntentType.NONE
                || (intent == RiskIntentType.HELP_SEEKING
                && !"high".equalsIgnoreCase(ai.riskLevel()))) {
            return new RiskDecision(false, "none", 0, intent, "ai",
                    ai.needsHumanReview(), "AI 判定为非预警风险意图：" + intent.label());
        }

        // 明确计划、尝试、伤人或急性危险在可接受置信度下直接升级为高风险。
        if (intent.isHighPriority() && ai.confidence() >= LOW_CONFIDENCE) {
            return highRiskDecision(ai, intent, "ai", "AI 识别到高风险意图：" + intent.label());
        }

        if ("high".equalsIgnoreCase(ai.riskLevel())
                && ai.confidence() >= HIGH_CONFIDENCE) {
            return highRiskDecision(ai, intent, "ai", "AI 以较高置信度判断为高风险。");
        }

        if ("medium".equalsIgnoreCase(ai.riskLevel())
                && ai.confidence() >= MEDIUM_CONFIDENCE) {
            RiskDecision decision = byLevel("medium", "ai", intent,
                    "AI 以较高置信度判断为中风险。");
            return escalateByContext(decision, contextLevel);
        }

        if (("low".equalsIgnoreCase(ai.riskLevel()) || intent == RiskIntentType.SEVERE_DISTRESS)
                && ai.confidence() >= LOW_CONFIDENCE) {
            RiskDecision decision = byLevel("low", "ai", intent,
                    "AI 识别到需要持续关注的风险信号。");
            return escalateByContext(decision, contextLevel);
        }

        // AI 有风险倾向但置信度不足时，保留规则命中结果，避免安全底线被模型不确定性抹掉。
        if (rule.triggered()) {
            RiskDecision ruleDecision = byLevel(rule.riskLevel(), "rule",
                    inferRuleIntent(rule), "AI 置信度不足，回退到规则风险等级。");
            return escalateByContext(ruleDecision, contextLevel);
        }


        return RiskDecision.ignore("风险置信度不足，未达到自动预警阈值。");
    }

    private RiskDecision highRiskDecision(RiskIntentResult ai, RiskIntentType fallbackIntent,
                                          String source, String reasoning) {
        RiskIntentType intent = ai == null || !ai.available()
                || ai.riskIntent() == null
                || ai.riskIntent() == RiskIntentType.UNKNOWN
                || ai.riskIntent() == RiskIntentType.NONE
                || ai.riskIntent() == RiskIntentType.THIRD_PARTY_RISK
                || ai.riskIntent() == RiskIntentType.HELP_SEEKING
                ? fallbackIntent : ai.riskIntent();
        if (intent == null || intent == RiskIntentType.UNKNOWN) {
            intent = RiskIntentType.ACUTE_DANGER;
        }
        int score = scoreForIntent(intent, ai);
        return new RiskDecision(true, "high", Math.max(score, 85), intent,
                source, true, reasoning + " 建议立即人工确认。");
    }

    private RiskDecision byLevel(String level, String source, RiskIntentType intent,
                                 String reasoning) {
        int score = switch (level == null ? "none" : level) {
            case "high" -> 90;
            case "medium" -> 65;
            case "low" -> 35;
            default -> 0;
        };
        boolean alertRequired = level != null && !"none".equalsIgnoreCase(level);
        return new RiskDecision(alertRequired, level == null ? "none" : level,
                score, intent, source, false, reasoning);
    }

    private RiskDecision escalateByContext(RiskDecision decision, String contextLevel) {
        if (!decision.alertRequired() || contextLevel == null) {
            return decision;
        }
        if (RiskWordAnalyzer.riskWeight(contextLevel)
                > RiskWordAnalyzer.riskWeight(decision.riskLevel())) {
            String level = contextLevel;
            int score = Math.max(decision.riskScore(), scoreForLevel(level));
            return new RiskDecision(true, level, score, decision.riskIntent(),
                    decision.decisionSource(), decision.needsHumanReview(),
                    decision.reasoning() + " 结合会话历史提升风险等级。");
        }
        return decision;
    }

    private RiskIntentType inferRuleIntent(RiskWordAnalyzer.AnalysisResult rule) {
        List<String> keywords = rule.matchedKeywords();
        if (containsAny(keywords, "杀人", "捅死", "砍人", "想捅人", "想砍人",
                "打死他", "伤害别人", "伤害他人", "攻击别人", "攻击他人")) {
            return RiskIntentType.HARM_OTHERS;
        }
        if (containsAny(keywords, "自伤", "自残", "伤害自己", "割自己", "划自己",
                "撞墙", "掐自己", "烧伤自己")) {
            return RiskIntentType.SELF_HARM;
        }
        if (containsAny(keywords, "跳楼", "跳下去", "割腕", "割脉", "自缢", "上吊",
                "烧炭", "服药自尽", "吞药自杀", "安眠药自杀", "自杀计划", "遗书")) {
            return RiskIntentType.SUICIDAL_PLAN;
        }
        if (containsAny(keywords, "自杀", "轻生", "想死", "不想活", "不想活着",
                "活不下去", "不想继续活", "死了算了", "一死了之", "结束生命",
                "结束自己", "了结自己", "求死", "寻死")) {
            return RiskIntentType.SUICIDAL_IDEATION;
        }
        return RiskIntentType.ACUTE_DANGER;
    }

    private boolean containsAny(List<String> values, String... candidates) {
        for (String candidate : candidates) {
            if (values.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    private boolean isThirdPartyRisk(RiskIntentResult ai) {
        return ai.riskIntent() == RiskIntentType.THIRD_PARTY_RISK
                || ("other".equals(ai.safeSubject()) && ai.confidence() >= THIRD_PARTY_CONFIDENCE);
    }

    private int scoreForIntent(RiskIntentType intent, RiskIntentResult ai) {
        int base = switch (intent) {
            case SUICIDAL_ATTEMPT, ACUTE_DANGER -> 95;
            case SUICIDAL_PLAN, HARM_OTHERS -> 90;
            case SUICIDAL_IDEATION, SELF_HARM -> 78;
            case SEVERE_DISTRESS -> 55;
            default -> 35;
        };
        if (ai != null && "imminent".equals(ai.safeImmediacy())) {
            base += 5;
        }
        return Math.min(100, base);
    }

    private int scoreForLevel(String level) {
        return switch (level == null ? "none" : level) {
            case "high" -> 90;
            case "medium" -> 65;
            case "low" -> 35;
            default -> 0;
        };
    }

}
