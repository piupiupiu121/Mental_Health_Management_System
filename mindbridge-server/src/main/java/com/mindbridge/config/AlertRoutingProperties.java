package com.mindbridge.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 预警自动分发与接警超时配置。 */
@Data
@Component
@ConfigurationProperties(prefix = "alert.routing")
public class AlertRoutingProperties {

    /** 是否启用超时未接警释放。 */
    private boolean timeoutEnabled = true;

    /** 高风险预分配后的接警时限（分钟）。 */
    private int highRiskTimeoutMinutes = 5;

    /** 其他风险预分配后的接警时限（分钟）。 */
    private int defaultTimeoutMinutes = 30;
}
