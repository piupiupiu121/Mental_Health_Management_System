package com.mindbridge.service.risk;

import java.util.Locale;

/** 对话意图：表示用户当前想完成的交流行为，用于调整回复策略。 */
public enum DialogueIntentType {
    VENTING("倾诉"),
    HELP_SEEKING("求助"),
    INFORMATION_QUERY("信息咨询"),
    CASUAL_CHAT("闲聊"),
    OTHER("其他"),
    UNKNOWN("未知");

    private final String label;

    DialogueIntentType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static DialogueIntentType normalize(String value) {
        if (value == null || value.isBlank()) {
            return UNKNOWN;
        }
        String candidate = value.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        try {
            return valueOf(candidate);
        } catch (IllegalArgumentException ignored) {
            return UNKNOWN;
        }
    }
}
