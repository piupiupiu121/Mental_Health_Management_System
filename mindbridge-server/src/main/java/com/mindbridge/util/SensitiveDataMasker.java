package com.mindbridge.util;

import org.springframework.stereotype.Component;

import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 对话文本脱敏工具。
 *
 * <p>用于疏导师端展示前的运行时脱敏，不修改数据库中的原始对话。</p>
 */
@Component
public class SensitiveDataMasker {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "([A-Za-z0-9])[A-Za-z0-9._%+-]*@([A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+)"
    );

    private static final Pattern MOBILE_PATTERN = Pattern.compile(
            "(?<!\\d)((?:\\+?86[- ]?)?1[3-9]\\d)(\\d{4})(\\d{4})(?!\\d)"
    );

    private static final Pattern LANDLINE_PATTERN = Pattern.compile(
            "(?<!\\d)(0\\d{2,3})[- ]?(\\d{3,4})(\\d{4})(?!\\d)"
    );

    private static final Pattern ID_CARD_18_PATTERN = Pattern.compile(
            "(?<!\\d)(\\d{6})(\\d{8})(\\d{3}[0-9Xx])(?!\\d)"
    );

    private static final Pattern ID_CARD_15_PATTERN = Pattern.compile(
            "(?<!\\d)(\\d{6})(\\d{6})(\\d{3})(?!\\d)"
    );

    private static final Pattern SOCIAL_ACCOUNT_PATTERN = Pattern.compile(
            "((?:微信(?:号)?|QQ)(?:号|账号)?[是为：:\\s]*)([A-Za-z0-9_-]{5,20})",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ADDRESS_PATTERN = Pattern.compile(
            "(地址|住址|住在|我家在|现居|居住在|所在地)([：:是为\\s]*)([^，。；！？!?\\n]{2,80}?)"
                    + "(?=$|[，。；！？!?\\n]|我(?:想|不|感|觉|最|现)|你(?:想|不)|但|但是|然后|所以|因为)"
    );

    private static final Pattern NAME_PATTERN = Pattern.compile(
            "(我叫|姓名是|姓名)([：:\\s]*)([\\u4e00-\\u9fa5·]{2,8})"
    );

    /**
     * 对文本中的常见个人敏感信息进行脱敏。
     */
    public String mask(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }

        String masked = replaceAll(EMAIL_PATTERN, text, m -> m.group(1) + "***@***");
        masked = replaceAll(MOBILE_PATTERN, masked, m -> m.group(1) + "****" + m.group(3));
        masked = replaceAll(LANDLINE_PATTERN, masked, m -> m.group(1) + "****" + m.group(3));
        masked = replaceAll(ID_CARD_18_PATTERN, masked, m -> m.group(1) + "********" + m.group(3));
        masked = replaceAll(ID_CARD_15_PATTERN, masked, m -> m.group(1) + "******" + m.group(3));
        masked = replaceAll(SOCIAL_ACCOUNT_PATTERN, masked, m -> m.group(1) + "[已脱敏]");
        masked = replaceAll(ADDRESS_PATTERN, masked, m -> m.group(1) + m.group(2) + "[已脱敏]");
        masked = replaceAll(NAME_PATTERN, masked, m -> m.group(1) + m.group(2) + "[已脱敏]");
        return masked;
    }

    /**
     * 对可能为空以及可能已经脱敏的字段安全处理。
     */
    public String maskNullable(String text) {
        return text == null ? null : mask(text);
    }

    private String replaceAll(Pattern pattern, String text, Function<Matcher, String> replacement) {
        Matcher matcher = pattern.matcher(text);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(result,
                    Matcher.quoteReplacement(replacement.apply(matcher)));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}