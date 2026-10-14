package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mindbridge.entity.AdminOperationLog;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AdminOperationLogMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AdminOperationLogService;
import com.mindbridge.vo.AdminOperationLogVO;
import com.mindbridge.vo.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AdminOperationLogServiceImpl implements AdminOperationLogService {

    @Autowired
    private AdminOperationLogMapper logMapper;

    @Autowired
    private UserMapper userMapper;

    @Override
    public void record(Long adminId, String module, String action, String targetType,
                       Long targetId, String summary, String ip, String userAgent,
                       boolean success, String errorMessage) {
        AdminOperationLog log = new AdminOperationLog();
        log.setAdminId(adminId);
        log.setModule(module);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setSummary(summary);
        log.setIp(ip);
        log.setUserAgent(userAgent);
        log.setSuccess(success ? 1 : 0);
        log.setErrorMessage(errorMessage);
        log.setCreateTime(LocalDateTime.now());
        logMapper.insert(log);
    }

    @Override
    public PageResult<AdminOperationLogVO> list(String module, String action, Long adminId,
                                                LocalDate startDate, LocalDate endDate,
                                                int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = Math.max(1, Math.min(size, 100));
        LambdaQueryWrapper<AdminOperationLog> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(module)) {
            wrapper.eq(AdminOperationLog::getModule, module.trim());
        }
        if (StringUtils.hasText(action)) {
            wrapper.eq(AdminOperationLog::getAction, action.trim());
        }
        if (adminId != null) {
            wrapper.eq(AdminOperationLog::getAdminId, adminId);
        }
        if (startDate != null) {
            wrapper.ge(AdminOperationLog::getCreateTime, startDate.atStartOfDay());
        }
        if (endDate != null) {
            wrapper.le(AdminOperationLog::getCreateTime, endDate.atTime(LocalTime.MAX));
        }
        wrapper.orderByDesc(AdminOperationLog::getCreateTime).orderByDesc(AdminOperationLog::getId);

        Page<AdminOperationLog> result = logMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<AdminOperationLog> records = result.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(pageNo, pageSize, result.getTotal(), Collections.emptyList());
        }

        Set<Long> adminIds = records.stream().map(AdminOperationLog::getAdminId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> adminNames = adminIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectBatchIds(adminIds).stream().collect(Collectors.toMap(
                        User::getUserId, this::displayName, (a, b) -> a));

        List<AdminOperationLogVO> items = records.stream().map(log -> {
            AdminOperationLogVO vo = new AdminOperationLogVO();
            vo.setId(log.getId());
            vo.setAdminId(log.getAdminId());
            vo.setAdminName(adminNames.getOrDefault(log.getAdminId(), "管理员"));
            vo.setModule(log.getModule());
            vo.setAction(log.getAction());
            vo.setTargetType(log.getTargetType());
            vo.setTargetId(log.getTargetId());
            vo.setSummary(log.getSummary());
            vo.setIp(log.getIp());
            vo.setSuccess(log.getSuccess());
            vo.setErrorMessage(log.getErrorMessage());
            vo.setCreateTime(log.getCreateTime());
            return vo;
        }).collect(Collectors.toList());
        return PageResult.of(pageNo, pageSize, result.getTotal(), items);
    }

    private String displayName(User user) {
        return user == null ? "管理员" : (StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername());
    }
}