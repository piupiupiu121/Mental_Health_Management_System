package com.mindbridge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.config.AlertRoutingProperties;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertTimeoutMonitorTest {

    @Mock
    private AlertRecordMapper alertRecordMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private AlertService alertService;

    @Mock
    private AlertRoutingProperties properties;

    @InjectMocks
    private AlertTimeoutMonitor monitor;

    @BeforeEach
    void setUp() {
        when(properties.isTimeoutEnabled()).thenReturn(true);
    }

    @Test
    void shouldReleaseHighRiskAlertAfterTimeout() {
        AlertRecord alert = alert(LocalDateTime.now().minusMinutes(10));
        alert.setRiskLevel("high");
        when(properties.getHighRiskTimeoutMinutes()).thenReturn(5);
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(alert));
        when(userMapper.selectById(4L)).thenReturn(activeCounselor(4L));

        monitor.releaseExpiredAssignments();

        verify(alertService).releaseToPublicPool(alert.getId(), 4L, "超过接警时限");
    }

    @Test
    void shouldReleaseWhenAssignedCounselorIsDisabled() {
        AlertRecord alert = alert(LocalDateTime.now());
        when(properties.getDefaultTimeoutMinutes()).thenReturn(30);
        User counselor = activeCounselor(4L);
        counselor.setStatus(0);
        when(alertRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(alert));
        when(userMapper.selectById(4L)).thenReturn(counselor);

        monitor.releaseExpiredAssignments();

        verify(alertService).releaseToPublicPool(alert.getId(), 4L, "疏导师账号不可用");
    }

    private AlertRecord alert(LocalDateTime assignedAt) {
        AlertRecord alert = new AlertRecord();
        alert.setId(9006L);
        alert.setRiskLevel("medium");
        alert.setStatus("pending");
        alert.setAssignedCounselorId(4L);
        alert.setAssignedAt(assignedAt);
        return alert;
    }

    private User activeCounselor(Long id) {
        User counselor = new User();
        counselor.setUserId(id);
        counselor.setRole("counselor");
        counselor.setStatus(1);
        return counselor;
    }
}
