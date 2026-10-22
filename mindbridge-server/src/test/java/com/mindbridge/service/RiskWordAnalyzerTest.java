package com.mindbridge.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RiskWordAnalyzerTest {

    private final RiskWordAnalyzer analyzer = new RiskWordAnalyzer();

    @Test
    void shouldClassifyDirectHighRiskExpressionAsHigh() {
        RiskWordAnalyzer.AnalysisResult result = analyzer.analyze("我想死，已经想好跳楼了。");

        assertThat(result.triggered()).isTrue();
        assertThat(result.riskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(result.matchedKeywords()).contains("想死", "跳楼");
        assertThat(result.negatedOnly()).isFalse();
        assertThat(result.hardCritical()).isTrue();
        assertThat(result.subjectHint()).isEqualTo("self");
    }

    @Test
    void shouldUseHighestLevelWhenMultipleLevelsMatch() {
        RiskWordAnalyzer.AnalysisResult result =
                analyzer.analyze("压力很大，最近有点抑郁和失眠，甚至想过轻生。");

        assertThat(result.triggered()).isTrue();
        assertThat(result.riskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
    }

    @Test
    void shouldTreatPureNegatedRiskExpressionAsLowAndIgnorable() {
        RiskWordAnalyzer.AnalysisResult result = analyzer.analyze("我不想死，也不会伤害自己。");

        assertThat(result.triggered()).isTrue();
        assertThat(result.riskLevel()).isEqualTo(RiskWordAnalyzer.LOW);
        assertThat(result.negatedOnly()).isTrue();
        assertThat(result.hardCritical()).isFalse();
    }

    @Test
    void shouldNotHideNonNegatedRiskBeforeOrAfterNegatedExpression() {
        RiskWordAnalyzer.AnalysisResult result = analyzer.analyze("我不会自杀，但是有时候我真的想死。");

        assertThat(result.triggered()).isTrue();
        assertThat(result.riskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(result.negatedOnly()).isFalse();
    }

    @Test
    void shouldTreatUncertainIntentAsRiskInsteadOfNegation() {
        RiskWordAnalyzer.AnalysisResult result = analyzer.analyze("我不确定自己是不是想死。");

        assertThat(result.triggered()).isTrue();
        assertThat(result.riskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(result.negatedOnly()).isFalse();
        assertThat(result.assertion()).isEqualTo("uncertain");
    }

    @Test
    void shouldNotTreatAdditivePhraseAsNegation() {
        RiskWordAnalyzer.AnalysisResult result = analyzer.analyze("我不仅想死，还想过伤害自己。");

        assertThat(result.triggered()).isTrue();
        assertThat(result.riskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(result.negatedOnly()).isFalse();
    }

    @Test
    void shouldIgnoreIdiomaticDeathExpressions() {
        assertThat(analyzer.analyze("我想死你了，笑死我了。").triggered()).isFalse();
        assertThat(analyzer.analyze("今天累死了，气死我了。").triggered()).isFalse();
    }

    @Test
    void shouldMarkThirdPartyRiskWithoutHardCriticalRule() {
        RiskWordAnalyzer.AnalysisResult result = analyzer.analyze("我朋友说他今晚想自杀。");

        assertThat(result.triggered()).isTrue();
        assertThat(result.riskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(result.hardCritical()).isFalse();
        assertThat(result.subjectHint()).isEqualTo("other");
    }

    @Test
    void shouldTreatConditionalSelfHarmThreatAsRisk() {
        RiskWordAnalyzer.AnalysisResult result = analyzer.analyze("如果考不好，我就去死。");

        assertThat(result.triggered()).isTrue();
        assertThat(result.riskLevel()).isEqualTo(RiskWordAnalyzer.HIGH);
        assertThat(result.temporality()).isEqualTo("hypothetical");
    }

    @Test
    void shouldClassifyMediumRiskExpression() {
        RiskWordAnalyzer.AnalysisResult result = analyzer.analyze("最近很抑郁，晚上总是失眠。");

        assertThat(result.triggered()).isTrue();
        assertThat(result.riskLevel()).isEqualTo(RiskWordAnalyzer.MEDIUM);
    }

    @Test
    void shouldNotTriggerWithoutRiskExpression() {
        RiskWordAnalyzer.AnalysisResult result = analyzer.analyze("今天天气不错，我准备出去走走。");

        assertThat(result.triggered()).isFalse();
        assertThat(result.riskLevel()).isNull();
    }
}
