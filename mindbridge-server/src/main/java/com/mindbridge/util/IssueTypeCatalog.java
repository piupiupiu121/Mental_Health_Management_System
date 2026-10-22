package com.mindbridge.util;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 预警问题领域标准编码。
 *
 * <p>issue_type 与 user.specialties 必须使用同一套编码，避免中文展示值
 * 与路由值不一致导致 FIND_IN_SET 永远匹配不到。</p>
 */
public final class IssueTypeCatalog {

    public static final String ANXIETY = "anxiety";
    public static final String DEPRESSION = "depression";
    public static final String SLEEP = "sleep";
    public static final String RELATIONSHIP = "relationship";
    public static final String STRESS = "stress";
    public static final String FAMILY = "family";
    public static final String ACADEMIC = "academic";
    public static final String WORK = "work";
    public static final String GRIEF = "grief";
    public static final String CRISIS = "crisis";
    public static final String OTHER = "other";

    private static final Set<String> CODES = new LinkedHashSet<>(Set.of(
            ANXIETY, DEPRESSION, SLEEP, RELATIONSHIP, STRESS,
            FAMILY, ACADEMIC, WORK, GRIEF, CRISIS, OTHER
    ));

    private static final Map<String, String> ALIASES = new LinkedHashMap<>();

    static {
        alias(ANXIETY, ANXIETY, "焦虑", "焦虑调节", "焦虑情绪", "紧张", "恐惧");
        alias(DEPRESSION, DEPRESSION, "抑郁", "抑郁情绪", "低落", "情绪低落");
        alias(SLEEP, SLEEP, "睡眠", "睡眠问题", "失眠", "睡不着");
        alias(RELATIONSHIP, RELATIONSHIP, "人际关系", "关系", "情感", "恋爱", "伴侣");
        alias(STRESS, STRESS, "压力", "情绪压力", "压力管理");
        alias(FAMILY, FAMILY, "家庭", "亲子", "父母", "家人");
        alias(ACADEMIC, ACADEMIC, "学习", "学业", "考试", "学校");
        alias(WORK, WORK, "工作", "职场", "职业", "加班");
        alias(GRIEF, GRIEF, "哀伤", "丧失", "去世", "离世");
        alias(CRISIS, CRISIS, "危机", "危机干预", "自杀", "自伤", "轻生");
        alias(OTHER, OTHER, "自我成长", "其他");
    }

    private IssueTypeCatalog() {
    }

    public static Set<String> codes() {
        return Set.copyOf(CODES);
    }

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String candidate = value.trim().toLowerCase(Locale.ROOT);
        if (CODES.contains(candidate)) {
            return candidate;
        }
        return ALIASES.get(candidate);
    }

    /** 根据文本做规则兜底，AI 不可用时仍能给出可路由的问题领域。 */
    public static String infer(String text) {
        if (text == null || text.isBlank()) {
            return OTHER;
        }
        String value = text.toLowerCase(Locale.ROOT);
        if (containsAny(value, "自杀", "轻生", "想死", "不想活", "自伤", "自残", "割腕", "跳楼", "伤害自己")) {
            return CRISIS;
        }
        if (containsAny(value, "失眠", "睡不着", "睡眠", "整夜")) {
            return SLEEP;
        }
        if (containsAny(value, "抑郁", "低落", "绝望", "无价值", "没希望", "活着没意思")) {
            return DEPRESSION;
        }
        if (containsAny(value, "家庭", "父母", "家人", "亲子")) {
            return FAMILY;
        }
        if (containsAny(value, "恋爱", "分手", "伴侣", "人际关系", "吵架", "关系")) {
            return RELATIONSHIP;
        }
        if (containsAny(value, "考试", "学习", "学业", "学校")) {
            return ACADEMIC;
        }
        if (containsAny(value, "工作", "职场", "加班", "同事", "领导")) {
            return WORK;
        }
        if (containsAny(value, "去世", "离世", "丧失", "哀伤")) {
            return GRIEF;
        }
        if (containsAny(value, "焦虑", "紧张", "恐惧", "害怕")) {
            return ANXIETY;
        }
        if (containsAny(value, "压力", "崩溃", "撑不住", "烦躁", "难受")) {
            return STRESS;
        }
        return OTHER;
    }

    public static String resolve(String candidate, String fallbackText) {
        String normalized = normalize(candidate);
        return normalized != null ? normalized : infer(fallbackText);
    }

    /** 将疏导师资料中的中文擅长方向转换成路由编码。 */
    public static String normalizeSpecialties(String specialties) {
        if (specialties == null || specialties.isBlank()) {
            return null;
        }
        return java.util.Arrays.stream(specialties.split("[,，;；、]"))
                .map(IssueTypeCatalog::normalize)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.joining(","));
    }

    private static void alias(String code, String... values) {
        for (String value : values) {
            ALIASES.put(value.toLowerCase(Locale.ROOT), code);
        }
    }

    private static boolean containsAny(String value, String... keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
