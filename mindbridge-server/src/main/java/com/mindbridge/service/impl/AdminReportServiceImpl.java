package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.CaseFeedback;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.CaseFeedbackMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AdminReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AdminReportServiceImpl implements AdminReportService {

    private static final int MAX_ROWS = 5000;
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired private UserMapper userMapper;
    @Autowired private AlertRecordMapper alertRecordMapper;
    @Autowired private CaseFeedbackMapper feedbackMapper;

    @Override
    public byte[] export(String type, int days) {
        int rangeDays = Math.max(1, Math.min(days, 365));
        LocalDateTime start = LocalDate.now().minusDays(rangeDays - 1L).atStartOfDay();
        String csv;
        switch (type) {
            case "users" -> csv = exportUsers();
            case "alerts" -> csv = exportAlerts(start);
            case "feedback" -> csv = exportFeedback(start);
            case "workload" -> csv = exportWorkload(start);
            default -> throw new IllegalArgumentException("不支持的报表类型");
        }
        return ("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8);
    }

    private String exportUsers() {
        List<User> users = userMapper.selectList(new LambdaQueryWrapper<User>()
                .orderByAsc(User::getUserId).last("LIMIT " + MAX_ROWS));
        CsvBuilder csv = new CsvBuilder();
        csv.row("用户ID", "用户名", "昵称", "角色", "状态", "手机号", "邮箱", "注册时间", "最后登录");
        for (User user : users) {
            csv.row(user.getUserId(), user.getUsername(), user.getNickname(), user.getRole(),
                    status(user.getStatus()), user.getPhone(), user.getEmail(), time(user.getCreateTime()), time(user.getLastLoginTime()));
        }
        return csv.toString();
    }

    private String exportAlerts(LocalDateTime start) {
        List<AlertRecord> alerts = alertRecordMapper.selectList(new LambdaQueryWrapper<AlertRecord>()
                .ge(AlertRecord::getCreateTime, start)
                .orderByDesc(AlertRecord::getCreateTime).last("LIMIT " + MAX_ROWS));
        Map<Long, String> names = userNames(alerts.stream().map(AlertRecord::getAssignedCounselorId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        CsvBuilder csv = new CsvBuilder();
        csv.row("案例ID", "来访者编号", "风险等级", "状态", "触发摘要", "负责疏导师", "创建时间", "处理时间", "结案时间");
        for (AlertRecord alert : alerts) {
            csv.row(alert.getId(), maskUserCode(alert.getUserId()), alert.getRiskLevel(), alert.getStatus(),
                    alert.getTriggerContent(), names.get(alert.getAssignedCounselorId()), time(alert.getCreateTime()),
                    time(alert.getHandledAt()), time(alert.getClosedAt()));
        }
        return csv.toString();
    }

    private String exportFeedback(LocalDateTime start) {
        List<CaseFeedback> feedbacks = feedbackMapper.selectList(new LambdaQueryWrapper<CaseFeedback>()
                .ge(CaseFeedback::getLastSubmittedAt, start)
                .orderByDesc(CaseFeedback::getLastSubmittedAt).last("LIMIT " + MAX_ROWS));
        Map<Long, User> users = userMap(feedbacks.stream().map(CaseFeedback::getCounselorId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        CsvBuilder csv = new CsvBuilder();
        csv.row("反馈ID", "案例ID", "疏导师", "总体", "响应速度", "专业程度", "沟通体验", "实际帮助", "状态", "提交时间");
        for (CaseFeedback feedback : feedbacks) {
            csv.row(feedback.getId(), feedback.getAlertId(), displayName(users.get(feedback.getCounselorId())),
                    feedback.getOverallScore(), feedback.getResponseSpeedScore(), feedback.getProfessionalismScore(),
                    feedback.getCommunicationScore(), feedback.getHelpfulnessScore(), feedback.getStatus(),
                    time(feedback.getLastSubmittedAt()));
        }
        return csv.toString();
    }

    private String exportWorkload(LocalDateTime start) {
        List<User> counselors = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "counselor").orderByAsc(User::getUserId));
        List<AlertRecord> alerts = alertRecordMapper.selectList(new LambdaQueryWrapper<AlertRecord>()
                .ge(AlertRecord::getCreateTime, start));
        List<CaseFeedback> feedbacks = feedbackMapper.selectList(new LambdaQueryWrapper<CaseFeedback>()
                .ge(CaseFeedback::getLastSubmittedAt, start));
        Map<Long, List<AlertRecord>> alertMap = alerts.stream().filter(a -> a.getAssignedCounselorId() != null)
                .collect(Collectors.groupingBy(AlertRecord::getAssignedCounselorId));
        Map<Long, List<CaseFeedback>> feedbackMap = feedbacks.stream().filter(f -> f.getCounselorId() != null)
                .collect(Collectors.groupingBy(CaseFeedback::getCounselorId));
        CsvBuilder csv = new CsvBuilder();
        csv.row("疏导师ID", "姓名", "状态", "承接案例", "已结案", "平均评分");
        for (User counselor : counselors) {
            List<AlertRecord> assigned = alertMap.getOrDefault(counselor.getUserId(), Collections.emptyList());
            long closed = assigned.stream().filter(a -> "closed".equals(a.getStatus())).count();
            double score = feedbackMap.getOrDefault(counselor.getUserId(), Collections.emptyList()).stream()
                    .map(CaseFeedback::getOverallScore).filter(Objects::nonNull)
                    .mapToInt(Integer::intValue).average().orElse(0);
            csv.row(counselor.getUserId(), displayName(counselor), status(counselor.getStatus()), assigned.size(), closed,
                    score == 0 ? "" : String.format("%.1f", score));
        }
        return csv.toString();
    }

    private Map<Long, User> userMap(Set<Long> ids) {
        if (ids.isEmpty()) return Collections.emptyMap();
        return userMapper.selectBatchIds(ids).stream().collect(Collectors.toMap(User::getUserId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, String> userNames(Set<Long> ids) {
        return userMap(ids).entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> displayName(e.getValue())));
    }

    private String status(Integer status) {
        return Integer.valueOf(1).equals(status) ? "启用" : "禁用";
    }

    private String time(LocalDateTime value) {
        return value == null ? "" : DATE_TIME.format(value);
    }

    private String displayName(User user) {
        if (user == null) return "";
        return StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername();
    }

    private String maskUserCode(Long userId) {
        return userId == null ? "" : "U" + String.format("%06d", userId);
    }

    private static class CsvBuilder {
        private final StringBuilder builder = new StringBuilder();

        void row(Object... values) {
            for (int i = 0; i < values.length; i++) {
                if (i > 0) builder.append(',');
                builder.append(escape(values[i]));
            }
            builder.append('\n');
        }

        private String escape(Object value) {
            String text = value == null ? "" : String.valueOf(value);
            return '"' + text.replace("\"", "\"\"") + '"';
        }

        @Override
        public String toString() {
            return builder.toString();
        }
    }
}