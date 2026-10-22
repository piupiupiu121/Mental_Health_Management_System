package com.mindbridge.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mindbridge.dto.AdminCreateCounselorRequest;
import com.mindbridge.dto.AdminUpdateUserRequest;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.entity.CaseFeedback;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.AlertRecordMapper;
import com.mindbridge.mapper.CaseFeedbackMapper;
import com.mindbridge.mapper.ConversationSessionMapper;
import com.mindbridge.mapper.EmotionCheckinMapper;
import com.mindbridge.mapper.PsychologicalAssessmentMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AdminUserService;
import com.mindbridge.util.IssueTypeCatalog;
import com.mindbridge.vo.AdminUserDetailVO;
import com.mindbridge.vo.AdminUserVO;
import com.mindbridge.vo.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AdminUserServiceImpl implements AdminUserService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private AlertRecordMapper alertRecordMapper;

    @Autowired
    private CaseFeedbackMapper feedbackMapper;

    @Autowired
    private PsychologicalAssessmentMapper assessmentMapper;

    @Autowired
    private EmotionCheckinMapper checkinMapper;

    @Autowired
    private ConversationSessionMapper sessionMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    public PageResult<AdminUserVO> listUsers(String role, Integer status, String keyword, int page, int size) {
        int pageNo = Math.max(1, page);
        int pageSize = Math.max(1, Math.min(size, 100));
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(role)) {
            wrapper.eq(User::getRole, role.trim());
        }
        if (status != null) {
            wrapper.eq(User::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            String value = keyword.trim();
            wrapper.and(w -> w.like(User::getUsername, value)
                    .or().like(User::getNickname, value)
                    .or().like(User::getPhone, value)
                    .or().like(User::getEmail, value));
        }
        wrapper.orderByDesc(User::getCreateTime).orderByDesc(User::getUserId);

        Page<User> result = userMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<User> users = result.getRecords();
        if (users.isEmpty()) {
            return PageResult.of(pageNo, pageSize, result.getTotal(), Collections.emptyList());
        }

        Set<Long> counselorIds = users.stream()
                .filter(user -> "counselor".equals(user.getRole()))
                .map(User::getUserId)
                .collect(Collectors.toSet());
        Map<Long, List<AlertRecord>> alertsByCounselor = counselorIds.isEmpty() ? Collections.emptyMap()
                : alertRecordMapper.selectList(new LambdaQueryWrapper<AlertRecord>()
                        .in(AlertRecord::getAssignedCounselorId, counselorIds))
                .stream().collect(Collectors.groupingBy(AlertRecord::getAssignedCounselorId));
        Map<Long, Double> scoreByCounselor = counselorIds.isEmpty() ? Collections.emptyMap()
                : feedbackMapper.selectList(new LambdaQueryWrapper<CaseFeedback>()
                        .in(CaseFeedback::getCounselorId, counselorIds))
                .stream()
                .filter(feedback -> feedback.getCounselorId() != null && feedback.getOverallScore() != null)
                .collect(Collectors.groupingBy(CaseFeedback::getCounselorId,
                        Collectors.averagingInt(CaseFeedback::getOverallScore)));

        List<AdminUserVO> items = users.stream()
                .map(user -> toVO(user, alertsByCounselor.getOrDefault(user.getUserId(), Collections.emptyList()),
                        scoreByCounselor.get(user.getUserId())))
                .collect(Collectors.toList());
        return PageResult.of(pageNo, pageSize, result.getTotal(), items);
    }

    @Override
    public AdminUserDetailVO getUserDetail(Long userId) {
        User user = requireUser(userId);
        AdminUserDetailVO detail = new AdminUserDetailVO();
        detail.setId(user.getUserId());
        detail.setUsername(user.getUsername());
        detail.setNickname(user.getNickname());
        detail.setRole(user.getRole());
        detail.setStatus(user.getStatus());
        detail.setPhone(user.getPhone());
        detail.setEmail(user.getEmail());
        detail.setAvatar(user.getAvatar());
        detail.setSpecialties(parseCodes(user.getSpecialties()));
        detail.setLastLoginTime(user.getLastLoginTime());
        detail.setCreateTime(user.getCreateTime());
        detail.setAlertCount(alertRecordMapper.selectCount(new LambdaQueryWrapper<AlertRecord>()
                .eq(AlertRecord::getUserId, userId)));
        long assigned = alertRecordMapper.selectCount(new LambdaQueryWrapper<AlertRecord>()
                .eq(AlertRecord::getAssignedCounselorId, userId));
        long closed = alertRecordMapper.selectCount(new LambdaQueryWrapper<AlertRecord>()
                .eq(AlertRecord::getAssignedCounselorId, userId).eq(AlertRecord::getStatus, "closed"));
        detail.setAssignedAlertCount(assigned);
        detail.setClosedAlertCount(closed);
        detail.setAssessmentCount(assessmentMapper.selectCount(new LambdaQueryWrapper<com.mindbridge.entity.PsychologicalAssessment>()
                .eq(com.mindbridge.entity.PsychologicalAssessment::getUserId, userId)));
        detail.setCheckinCount(checkinMapper.selectCount(new LambdaQueryWrapper<com.mindbridge.entity.EmotionCheckin>()
                .eq(com.mindbridge.entity.EmotionCheckin::getUserId, userId)));
        detail.setConversationCount(sessionMapper.selectCount(new LambdaQueryWrapper<com.mindbridge.entity.ConversationSession>()
                .eq(com.mindbridge.entity.ConversationSession::getUserId, userId)));
        List<CaseFeedback> feedbacks = feedbackMapper.selectList(new LambdaQueryWrapper<CaseFeedback>()
                .eq(CaseFeedback::getCounselorId, userId));
        double average = feedbacks.stream().map(CaseFeedback::getOverallScore).filter(Objects::nonNull)
                .mapToInt(Integer::intValue).average().orElse(0);
        detail.setAverageFeedbackScore(roundOne(average));
        return detail;
    }

    @Override
    public PageResult<AdminUserVO> listCounselors(String keyword, Integer status, int page, int size) {
        return listUsers("counselor", status, keyword, page, size);
    }

    @Override
    public Long createCounselor(AdminCreateCounselorRequest request) {
        if (userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, request.getUsername().trim())) > 0) {
            throw new IllegalArgumentException("用户名已存在");
        }
        if (StringUtils.hasText(request.getEmail())
                && userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getEmail, request.getEmail().trim())) > 0) {
            throw new IllegalArgumentException("邮箱已被使用");
        }
        User user = new User();
        user.setUsername(request.getUsername().trim());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(StringUtils.hasText(request.getNickname())
                ? request.getNickname().trim() : request.getUsername().trim());
        user.setPhone(normalize(request.getPhone()));
        user.setEmail(normalize(request.getEmail()));
        user.setRole("counselor");
        user.setStatus(1);
        user.setAnonymousMode(false);
        String specialties = IssueTypeCatalog.normalizeSpecialties(request.getSpecialties());
        if (!StringUtils.hasText(specialties)) {
            throw new IllegalArgumentException("请至少选择一个擅长方向");
        }
        user.setSpecialties(specialties);
        userMapper.insert(user);
        return user.getUserId();
    }

    @Override
    public void updateProfile(Long userId, AdminUpdateUserRequest request) {
        User user = requireUser(userId);
        user.setNickname(normalize(request.getNickname()));
        user.setPhone(normalize(request.getPhone()));
        user.setEmail(normalize(request.getEmail()));
        if ("counselor".equals(user.getRole()) && request.getSpecialties() != null) {
            String specialties = IssueTypeCatalog.normalizeSpecialties(request.getSpecialties());
            user.setSpecialties(specialties == null ? "" : specialties);
        }
        userMapper.updateById(user);
    }

    @Override
    public void updateStatus(Long userId, Integer status, Long operatorId) {
        User user = requireUser(userId);
        if (status == null || (status != 0 && status != 1)) {
            throw new IllegalArgumentException("状态只能为0或1");
        }
        if (status == 0 && Objects.equals(userId, operatorId)) {
            throw new IllegalArgumentException("不能禁用当前登录账号");
        }
        if (status == 0 && "admin".equals(user.getRole())) {
            long activeAdmins = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getRole, "admin").eq(User::getStatus, 1));
            if (activeAdmins <= 1) {
                throw new IllegalArgumentException("至少需要保留一个启用状态的管理员");
            }
        }
        User update = new User();
        update.setUserId(userId);
        update.setStatus(status);
        userMapper.updateById(update);
    }

    @Override
    public String resetPassword(Long userId) {
        User user = requireUser(userId);
        String password = RandomUtil.randomString("ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789", 10);
        User update = new User();
        update.setUserId(user.getUserId());
        update.setPassword(passwordEncoder.encode(password));
        userMapper.updateById(update);
        return password;
    }

    private AdminUserVO toVO(User user, List<AlertRecord> alerts, Double averageScore) {
        AdminUserVO vo = new AdminUserVO();
        vo.setId(user.getUserId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRole(user.getRole());
        vo.setStatus(user.getStatus());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setAvatar(user.getAvatar());
        vo.setSpecialties(parseCodes(user.getSpecialties()));
        vo.setLastLoginTime(user.getLastLoginTime());
        vo.setCreateTime(user.getCreateTime());
        vo.setAssignedAlertCount((long) alerts.size());
        vo.setClosedAlertCount(alerts.stream().filter(alert -> "closed".equals(alert.getStatus())).count());
        vo.setAverageFeedbackScore(roundOne(averageScore == null ? 0 : averageScore));
        return vo;
    }

    private User requireUser(Long userId) {
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("账号不存在");
        }
        return user;
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private List<String> parseCodes(String value) {
        if (!StringUtils.hasText(value)) {
            return Collections.emptyList();
        }
        return java.util.Arrays.stream(value.split(","))
                .map(IssueTypeCatalog::normalize)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private double roundOne(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
