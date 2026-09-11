package com.mindbridge.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SensitiveDataMaskerTest {

    private final SensitiveDataMasker masker = new SensitiveDataMasker();

    @Test
    void shouldMaskCommonPersonalInformation() {
        String source = "我叫张三，手机号13812345678，邮箱zhang@example.com，"
                + "身份证110101199001011234，住在北京市朝阳区。";

        String masked = masker.mask(source);

        assertThat(masked)
                .contains("我叫[已脱敏]")
                .contains("138****5678")
                .contains("z***@***")
                .contains("110101********1234")
                .contains("住在[已脱敏]")
                .doesNotContain("张三", "13812345678", "zhang@example.com", "110101199001011234", "北京市朝阳区");
    }

    @Test
    void shouldMaskSocialAccount() {
        String masked = masker.mask("我的微信号是mindbridge123，QQ：987654321。");

        assertThat(masked).contains("微信号是[已脱敏]", "QQ：[已脱敏]");
        assertThat(masked).doesNotContain("mindbridge123", "987654321");
    }

    @Test
    void shouldKeepRiskKeywordVisibleAfterMasking() {
        String masked = masker.mask("我手机号13812345678，我想死。");

        assertThat(masked).contains("138****5678", "想死");
        assertThat(masked).doesNotContain("13812345678");
    }

    @Test
    void shouldReturnNullOrBlankUnchanged() {
        assertThat(masker.mask(null)).isNull();
        assertThat(masker.mask("   ")).isEqualTo("   ");
    }
}