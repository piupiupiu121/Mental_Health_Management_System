package com.mindbridge.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * DeepSeek 大模型 API 配置属性
 */
@Data
@Component
@ConfigurationProperties(prefix = "deepseek")
public class DeepSeekProperties {

    /** API 密钥 */
    private String apiKey;

    /** API 基础地址 */
    private String baseUrl = "https://api.deepseek.com/v1";

    /** 模型名称 */
    private String model = "deepseek-v4-flash";

    /**
     * 响应延迟（毫秒），用于前端模拟倾听状态
     * 配置路径：chat.response-delay-ms
     */
    private Integer responseDelayMs = 1500;
}
