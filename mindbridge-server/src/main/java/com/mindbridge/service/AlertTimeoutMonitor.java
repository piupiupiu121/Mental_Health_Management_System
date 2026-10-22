package com.mindbridge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.config.AlertRoutingProperties;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/** 扫描超时未接警或归属疏导师不可用的预分配预警。 */
@Slf4j
@Component
public class AlertTimeoutMonitor {

    @Autowired
    private AlertRecordMapper alertRecordMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private AlertService alertService;

    @Autowired
    private AlertRoutingProperties properties;

    @Scheduled(fixedDelayString = "${alert.routing.scan-interval-ms:60000}",
            initialDelayString = "${alert.routing.initial-delay-ms:120000}")
    public void releaseExpiredAssignments() {
        if (!properties.isTimeoutEnabled()) {
            return;
        }
        List<AlertRecord> pending = alertRecordMapper.selectList(new LambdaQueryWrapper<AlertRecord>()
                .eq(AlertRecord::getStatus, "pending")
                .isNotNull(AlertRecord::getAssignedCounselorId)
                .orderByAsc(AlertRecord::getAssignedAt)
                .last("LIMIT 200"));
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        for (AlertRecord alert : pending) {
            Long counselorId = alert.getAssignedCounselorId();
            User counselor = userMapper.selectById(counselorId);
            boolean unavailable = counselor == null
                    || !"counselor".equals(counselor.getRole())
                    || !Integer.valueOf(1).equals(counselor.getStatus());
            LocalDateTime assignedAt = alert.getAssignedAt() != null
                    ? alert.getAssignedAt() : alert.getUpdateTime();
            int timeoutMinutes = "high".equals(alert.getRiskLevel())
                    ? properties.getHighRiskTimeoutMinutes()
                    : properties.getDefaultTimeoutMinutes();
            boolean expired = assignedAt != null && assignedAt.isBefore(now.minusMinutes(timeoutMinutes));
            if (!unavailable && !expired) {
                continue;
            }
            String reason = unavailable ? "疏导师账号不可用" : "超过接警时限";
            alertService.releaseToPublicPool(alert.getId(), counselorId, reason);
            log.warn("[预警超时] alertId={}, counselorId={}, reason={}", alert.getId(), counselorId, reason);
        }
    }
}
