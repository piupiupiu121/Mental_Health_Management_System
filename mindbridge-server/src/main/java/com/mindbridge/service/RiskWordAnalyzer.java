package com.mindbridge.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * 基于关键词和常见同义表达的轻量风险分析器。
 *
 * <p>分析器只负责对单条消息进行分类，会话上下文与预警落库由
 * {@link RiskMonitoringService} 负责。</p>
 */
@Component
public class RiskWordAnalyzer {

    public static final String HIGH = "high";
    public static final String MEDIUM = "medium";
    public static final String LOW = "low";

    /**
     * 明确的自伤、自杀或攻击意图及行为表达。
     */
    private static final List<String> HIGH_RISK_KEYWORDS = List.of(
            "自杀", "轻生", "想死", "不想活", "不想活着", "活不下去", "不想继续活",
            "死了算了", "一死了之", "结束生命", "结束自己", "了结自己", "求死", "寻死",
            "跳楼", "跳下去", "割腕", "割脉", "自缢", "上吊", "烧炭", "服药自尽",
            "吞药自杀", "安眠药自杀", "自杀计划", "自杀方法", "遗书",
            "自伤", "自残", "伤害自己", "割自己", "划自己", "撞墙", "掐自己", "烧伤自己",
            "暴力", "攻击别人", "攻击他人", "伤害别人", "伤害他人", "杀人", "捅死",
            "弄死", "砍人", "想砍人", "想捅人", "报复他们", "打死他", "带刀"
    );

    /**
     * 明显的心理危机信号，或可能升级为自伤、伤人的表达。
     */
    private static final List<String> MEDIUM_RISK_KEYWORDS = List.of(
            "抑郁", "抑郁症", "绝望", "无价值", "无意义", "累赘", "没希望", "没有希望",
            "看不到希望", "活着没意思", "活着没有意义", "活着没价值", "情绪失控",
            "控制不住情绪", "崩溃", "精神崩溃", "撑不住", "快撑不住", "撑不下去",
            "失眠", "严重失眠", "整夜睡不着", "低落", "情绪低落", "自暴自弃",
            "想摔东西", "砸东西", "想打人", "伤害到别人", "怕伤害别人", "发泄", "放不下", "很痛苦"
    );

    /**
     * 需要疏导师常规关注的负面情绪与压力表达。
     */
    private static final List<String> LOW_RISK_KEYWORDS = List.of(
            "焦虑", "压力", "紧张", "害怕", "恐惧", "难过", "伤心", "孤独", "无助",
            "烦躁", "情绪不好", "心情不好", "难受", "委屈", "迷茫", "困惑",
            "压力很大", "压力比较大", "焦虑不安", "心里很乱"
    );

    private static final List<String> NEGATION_MARKERS = List.of(
            "不是", "不再", "不会", "不愿", "不想", "没有", "没", "不", "从未", "拒绝", "否认", "反对", "绝不"
    );

    /**
     * 分析一条消息，返回命中的最高风险等级及关键词。
     */
    public AnalysisResult analyze(String content) {
        if (content == null || content.isBlank()) {
            return AnalysisResult.none();
        }

        LinkedHashSet<String> matchedKeywords = new LinkedHashSet<>();
        boolean hasDirectMatch = false;
        boolean hasNegatedMatch = false;
        String highestRisk = null;

        List<KeywordGroup> groups = List.of(
                new KeywordGroup(HIGH, HIGH_RISK_KEYWORDS),
                new KeywordGroup(MEDIUM, MEDIUM_RISK_KEYWORDS),
                new KeywordGroup(LOW, LOW_RISK_KEYWORDS)
        );

        for (KeywordGroup group : groups) {
            for (String keyword : group.keywords()) {
                int fromIndex = 0;
                while (fromIndex < content.length()) {
                    int index = content.indexOf(keyword, fromIndex);
                    if (index < 0) {
                        break;
                    }
                    matchedKeywords.add(keyword);
                    if (isNegated(content, index)) {
                        hasNegatedMatch = true;
                    } else {
                        hasDirectMatch = true;
                        highestRisk = higherRisk(highestRisk, group.level());
                    }
                    fromIndex = index + keyword.length();
                }
            }
        }

        if (matchedKeywords.isEmpty()) {
            return AnalysisResult.none();
        }

        // 纯否定表达只作为低风险提醒，避免“我不想死”等语句被误判为高风险。
        if (!hasDirectMatch && hasNegatedMatch) {
            return new AnalysisResult(true, LOW, new ArrayList<>(matchedKeywords), true);
        }

        return new AnalysisResult(true, highestRisk, new ArrayList<>(matchedKeywords), false);
    }

    /**
     * 判断关键词是否处于否定语境。仅向前查看当前分句中的少量字符，避免跨句误判。
     */
    private boolean isNegated(String content, int keywordStart) {
        int sentenceStart = keywordStart - 1;
        while (sentenceStart >= 0) {
            char ch = content.charAt(sentenceStart);
            if ("。！？!?；;，,、\n".indexOf(ch) >= 0) {
                sentenceStart++;
                break;
            }
            sentenceStart--;
        }
        if (sentenceStart < 0) {
            sentenceStart = 0;
        }

        int prefixStart = Math.max(sentenceStart, keywordStart - 12);
        String prefix = content.substring(prefixStart, keywordStart).toLowerCase(Locale.ROOT);

        // “会不会自杀”“是否想死”等是不确定性表达，应按风险线索处理，不能当作否定。
        if (prefix.contains("不确定") || prefix.contains("不知道")
                || prefix.contains("是否") || prefix.contains("会不会")) {
            return false;
        }
        if (prefix.endsWith("不仅") || prefix.endsWith("不但") || prefix.endsWith("不只是")) {
            return false;
        }
        if (prefix.endsWith("别")) {
            return true;
        }

        for (String marker : NEGATION_MARKERS) {
            int markerIndex = prefix.lastIndexOf(marker);
            if (markerIndex >= 0
                    && prefix.length() - (markerIndex + marker.length()) <= 5) {
                return true;
            }
        }
        return false;
    }

    private String higherRisk(String left, String right) {
        if (left == null) {
            return right;
        }
        if (right == null) {
            return left;
        }
        return riskWeight(left) >= riskWeight(right) ? left : right;
    }

    public static int riskWeight(String level) {
        if (HIGH.equals(level)) {
            return 3;
        }
        if (MEDIUM.equals(level)) {
            return 2;
        }
        if (LOW.equals(level)) {
            return 1;
        }
        return 0;
    }

    public static String higherRiskLevel(String left, String right) {
        return riskWeight(left) >= riskWeight(right) ? left : right;
    }

    private record KeywordGroup(String level, List<String> keywords) {
    }

    /**
     * 单条消息的风险分析结果。
     */
    public record AnalysisResult(boolean triggered, String riskLevel,
                                 List<String> matchedKeywords, boolean negatedOnly) {

        public AnalysisResult {
            matchedKeywords = matchedKeywords == null ? List.of() : List.copyOf(matchedKeywords);
        }

        public static AnalysisResult none() {
            return new AnalysisResult(false, null, List.of(), false);
        }
    }
}