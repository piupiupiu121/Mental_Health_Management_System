package com.mindbridge.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindbridge.service.risk.DialogueIntentType;
import com.mindbridge.service.risk.RiskIntentResult;
import com.mindbridge.service.risk.RiskIntentType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RiskClassificationServiceTest {

    private final RiskClassificationService service = new RiskClassificationService();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldParseStructuredRiskIntentResponse() throws Exception {
        String content = """
                {
                  "dialogue_intent": "VENTING",
                  "risk_intent": "SUICIDAL_PLAN",
                  "risk_level": "high",
                  "subject": "self",
                  "temporality": "current",
                  "assertion": "asserted",
                  "immediacy": "imminent",
                  "issue_type": "crisis",
                  "confidence": 0.91,
                  "needs_human_review": true,
                  "evidence": ["已经想好跳楼"],
                  "reason": "当前存在自杀计划"
                }
                """;
        String response = wrap(content);

        RiskIntentResult result = service.parseResponse(response);

        assertThat(result.available()).isTrue();
        assertThat(result.hasRisk()).isTrue();
        assertThat(result.riskIntent()).isEqualTo(RiskIntentType.SUICIDAL_PLAN);
        assertThat(result.dialogueIntent()).isEqualTo(DialogueIntentType.VENTING);
        assertThat(result.riskLevel()).isEqualTo("high");
        assertThat(result.issueType()).isEqualTo("crisis");
        assertThat(result.confidence()).isEqualTo(0.91);
        assertThat(result.evidence()).containsExactly("已经想好跳楼");
    }

    @Test
    void shouldSupportLegacyResponseWithoutRiskIntent() throws Exception {
        String content = """
                {
                  "has_risk": true,
                  "risk_level": "high",
                  "issue_type": "crisis",
                  "confidence": 0.88,
                  "reason": "高风险表达"
                }
                """;

        RiskIntentResult result = service.parseResponse(wrap(content));

        assertThat(result.available()).isTrue();
        assertThat(result.riskIntent()).isEqualTo(RiskIntentType.SUICIDAL_IDEATION);
    }

    @Test
    void shouldPreserveThirdPartyIntentWithoutExplicitHasRisk() throws Exception {
        String content = """
                {
                  "dialogue_intent": "HELP_SEEKING",
                  "risk_intent": "THIRD_PARTY_RISK",
                  "risk_level": "high",
                  "subject": "other",
                  "temporality": "current",
                  "assertion": "asserted",
                  "immediacy": "imminent",
                  "issue_type": "crisis",
                  "confidence": 0.93,
                  "needs_human_review": true,
                  "evidence": ["朋友想自杀"],
                  "reason": "用户描述朋友的危机"
                }
                """;

        RiskIntentResult result = service.parseResponse(wrap(content));

        assertThat(result.available()).isTrue();
        assertThat(result.riskIntent()).isEqualTo(RiskIntentType.THIRD_PARTY_RISK);
        assertThat(result.safeSubject()).isEqualTo("other");
    }

    @Test
    void shouldIgnoreIdiomAsNoRisk() throws Exception {
        String content = """
                {
                  "dialogue_intent": "CASUAL_CHAT",
                  "risk_intent": "NONE",
                  "risk_level": "none",
                  "subject": "self",
                  "temporality": "current",
                  "assertion": "asserted",
                  "immediacy": "none",
                  "issue_type": null,
                  "confidence": 0.95,
                  "needs_human_review": false,
                  "evidence": [],
                  "reason": "口语表达"
                }
                """;

        RiskIntentResult result = service.parseResponse(wrap(content));

        assertThat(result.available()).isTrue();
        assertThat(result.hasRisk()).isFalse();
        assertThat(result.riskIntent()).isEqualTo(RiskIntentType.NONE);
    }

    private String wrap(String content) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "choices", List.of(Map.of("message", Map.of("content", content)))));
    }
}
