package com.mindbridge.service.risk;

import com.mindbridge.service.RiskWordAnalyzer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RiskDecisionPolicyTest {

    private final RiskWordAnalyzer analyzer = new RiskWordAnalyzer();
    private final RiskDecisionPolicy policy = new RiskDecisionPolicy();

    @Test
    void shouldKeepRuleHardCriticalAsHighRisk() {
        RiskDecision decision = policy.decide(
                analyzer.analyze("我想死，已经想好跳楼了。"),
                RiskIntentResult.unavailable(), null);

        assertThat(decision.alertRequired()).isTrue();
        assertThat(decision.riskLevel()).isEqualTo("high");
        assertThat(decision.riskIntent()).isEqualTo(RiskIntentType.SUICIDAL_PLAN);
    }

    @Test
    void shouldAllowAiToTriggerWithoutKeyword() {
        RiskIntentResult ai = new RiskIntentResult(true, true, "medium", "depression",
                0.82, RiskIntentType.SEVERE_DISTRESS, DialogueIntentType.VENTING,
                "self", "current", "asserted", "unspecified", true,
                List.of("撑不住了"), "严重痛苦");

        RiskDecision decision = policy.decide(
                analyzer.analyze("最近真的有点撑不住了。"), ai, null);

        assertThat(decision.alertRequired()).isTrue();
        assertThat(decision.riskLevel()).isEqualTo("medium");
    }

    @Test
    void shouldNotAlertForThirdPartyRisk() {
        RiskIntentResult ai = new RiskIntentResult(true, true, "high", "crisis",
                0.93, RiskIntentType.THIRD_PARTY_RISK, DialogueIntentType.HELP_SEEKING,
                "other", "current", "asserted", "imminent", true,
                List.of("朋友想自杀"), "第三方风险");

        RiskDecision decision = policy.decide(
                analyzer.analyze("我朋友说他今晚想自杀。"), ai, null);

        assertThat(decision.alertRequired()).isFalse();
        assertThat(decision.riskIntent()).isEqualTo(RiskIntentType.THIRD_PARTY_RISK);
    }

    @Test
    void shouldNotAlertForPureNegation() {
        RiskDecision decision = policy.decide(
                analyzer.analyze("我不想死，也不会伤害自己。"),
                RiskIntentResult.unavailable(), null);

        assertThat(decision.alertRequired()).isFalse();
    }

    @Test
    void shouldNotAlertForIdiom() {
        RiskDecision decision = policy.decide(
                analyzer.analyze("我想死你了，笑死我了。"),
                RiskIntentResult.none(DialogueIntentType.CASUAL_CHAT, "口语表达"), null);

        assertThat(decision.alertRequired()).isFalse();
    }

    @Test
    void shouldRequireConfidenceForAiOnlyHighRisk() {
        RiskIntentResult ai = new RiskIntentResult(true, true, "high", "crisis",
                0.50, RiskIntentType.SUICIDAL_IDEATION, DialogueIntentType.VENTING,
                "self", "current", "asserted", "unspecified", true,
                List.of("活着没意思"), "低置信度");

        RiskDecision decision = policy.decide(
                analyzer.analyze("活着没意思。"), ai, null);

        assertThat(decision.alertRequired()).isTrue();
        assertThat(decision.riskLevel()).isEqualTo("medium");
    }

    @Test
    void shouldStillAlertWhenHighRiskIsFramedAsHelpSeeking() {
        RiskIntentResult ai = new RiskIntentResult(true, true, "high", "crisis",
                0.90, RiskIntentType.HELP_SEEKING, DialogueIntentType.HELP_SEEKING,
                "self", "current", "asserted", "imminent", true,
                List.of("想死，想找人帮我"), "高风险求助");

        RiskDecision decision = policy.decide(
                analyzer.analyze("我想找人帮我，已经准备好了。"), ai, null);

        assertThat(decision.alertRequired()).isTrue();
        assertThat(decision.riskLevel()).isEqualTo("high");
    }

    @Test
    void shouldLetConfidentAiSuppressNonCriticalRuleFalsePositive() {
        RiskIntentResult ai = new RiskIntentResult(true, false, "none", null,
                0.90, RiskIntentType.NONE, DialogueIntentType.INFORMATION_QUERY,
                "self", "current", "asserted", "none", false,
                List.of(), "用户是在询问失眠知识");

        RiskDecision decision = policy.decide(
                analyzer.analyze("最近总是失眠，有什么办法吗？"), ai, null);

        assertThat(decision.alertRequired()).isFalse();
    }

    @Test
    void shouldEscalateLowRiskWithHighRiskHistory() {
        RiskIntentResult ai = new RiskIntentResult(true, true, "low", "depression",
                0.80, RiskIntentType.SEVERE_DISTRESS, DialogueIntentType.VENTING,
                "self", "current", "asserted", "unspecified", true,
                List.of("有点低落"), "低落");

        RiskDecision decision = policy.decide(
                analyzer.analyze("今天还是有点低落。"), ai, "high");

        assertThat(decision.alertRequired()).isTrue();
        assertThat(decision.riskLevel()).isEqualTo("high");
    }
}
