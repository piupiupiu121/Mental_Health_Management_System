package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.dto.FeedbackSubmitRequest;
import com.mindbridge.dto.FeedbackTransferRequest;
import com.mindbridge.entity.*;
import com.mindbridge.exception.ForbiddenException;
import com.mindbridge.mapper.*;
import com.mindbridge.service.CaseFeedbackService;
import com.mindbridge.util.AESUtil;
import com.mindbridge.vo.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

/** 案例反馈业务实现。 */
@Slf4j
@Service
public class CaseFeedbackServiceImpl implements CaseFeedbackService {

    private static final int MAX_FILES_PER_MESSAGE = 5;
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final long FEEDBACK_LOCK_DAYS = 30L;
    private static final Path PRIVATE_UPLOAD_ROOT = Paths.get("private_feedback_uploads").toAbsolutePath().normalize();
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "webp", "gif", "pdf", "doc", "docx", "txt");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif",
            "application/pdf", "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "text/plain", "application/octet-stream");

    @Autowired private CaseFeedbackMapper feedbackMapper;
    @Autowired private CaseFeedbackHistoryMapper historyMapper;
    @Autowired private CaseFeedbackMessageMapper messageMapper;
    @Autowired private CaseFeedbackAttachmentMapper attachmentMapper;
    @Autowired private CaseFeedbackNotificationMapper notificationMapper;
    @Autowired private AlertTransferLogMapper transferLogMapper;
    @Autowired private AlertRecordMapper alertRecordMapper;
    @Autowired private UserMapper userMapper;
    @Override
    public List<FeedbackCaseVO> listUserCases(Long userId) {
        List<AlertRecord> alerts = alertRecordMapper.selectList(new LambdaQueryWrapper<AlertRecord>()
                .eq(AlertRecord::getUserId, userId)
                .isNotNull(AlertRecord::getAssignedCounselorId)
                .in(AlertRecord::getStatus, "processing", "closed", "ignored")
                .orderByDesc(AlertRecord::getCreateTime));
        Map<Long, CaseFeedback> feedbackMap = feedbackMapper.selectList(
                        new LambdaQueryWrapper<CaseFeedback>().eq(CaseFeedback::getUserId, userId))
                .stream().collect(Collectors.toMap(CaseFeedback::getAlertId, f -> f, (a, b) -> a));
        Map<Long, String> counselorNames = counselorNameMap(alerts.stream()
                .map(AlertRecord::getAssignedCounselorId).filter(Objects::nonNull).collect(Collectors.toSet()));

        List<FeedbackCaseVO> result = new ArrayList<>();
        for (AlertRecord alert : alerts) {
            CaseFeedback feedback = feedbackMap.get(alert.getId());
            if (!"processing".equals(alert.getStatus()) && !"closed".equals(alert.getStatus()) && feedback == null) {
                continue;
            }
            FeedbackCaseVO vo = new FeedbackCaseVO();
            vo.setAlertId(alert.getId());
            vo.setFeedbackId(feedback == null ? null : feedback.getId());
            vo.setCounselorId(alert.getAssignedCounselorId());
            vo.setCounselorName(counselorNames.get(alert.getAssignedCounselorId()));
            vo.setRiskLevel(alert.getRiskLevel());
            vo.setAlertStatus(alert.getStatus());
            vo.setSubmitted(feedback != null);
            vo.setLocked(isCaseReadOnly(alert));
            vo.setLockTime(calculateLockTime(alert));
            vo.setClosedAt(alert.getClosedAt());
            vo.setEditable(isCaseEditable(alert));
            vo.setFeedbackUpdateTime(feedback == null ? null : feedback.getUpdateTime());
            result.add(vo);
        }
        return result;
    }

    @Override
    public FeedbackDetailVO getUserCaseDetail(Long alertId, Long userId) {
        AlertRecord alert = requireAlert(alertId);
        if (!Objects.equals(alert.getUserId(), userId)) {
            throw new ForbiddenException("无权查看该案例反馈");
        }
        CaseFeedback feedback = findByAlertId(alertId);
        if (feedback == null) {
            return emptyDetail(alert, userId);
        }
        return buildDetail(feedback, alert, userId, "user");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeedbackDetailVO submitFeedback(Long alertId, Long userId, FeedbackSubmitRequest request,
                                           List<MultipartFile> files) {
        AlertRecord alert = requireAlert(alertId);
        if (!Objects.equals(alert.getUserId(), userId)) {
            throw new ForbiddenException("只能提交自己的案例反馈");
        }
        requireFeedbackSubmissionAllowed(alert);
        validateScores(request);
        validateFiles(files);

        LocalDateTime now = LocalDateTime.now();
        CaseFeedback feedback = findByAlertId(alertId);
        boolean created = feedback == null;
        if (created) {
            feedback = new CaseFeedback();
            feedback.setAlertId(alertId);
            feedback.setUserId(userId);
            feedback.setVersion(1);
            feedback.setFirstSubmittedAt(now);
            feedback.setCreateTime(now);
        } else {
            if (!Objects.equals(feedback.getUserId(), userId)) {
                throw new ForbiddenException("无权修改该案例反馈");
            }
            feedback.setVersion(feedback.getVersion() == null ? 2 : feedback.getVersion() + 1);
        }
        feedback.setCounselorId(alert.getAssignedCounselorId());
        feedback.setOverallScore(request.getOverallScore());
        feedback.setResponseSpeedScore(request.getResponseSpeedScore());
        feedback.setProfessionalismScore(request.getProfessionalismScore());
        feedback.setCommunicationScore(request.getCommunicationScore());
        feedback.setHelpfulnessScore(request.getHelpfulnessScore());
        feedback.setComment(normalizeText(request.getComment()));
        feedback.setStatus("pending");
        feedback.setLastSubmittedAt(now);
        feedback.setUpdateTime(now);
        if (created) {
            feedbackMapper.insert(feedback);
        } else {
            feedbackMapper.updateById(feedback);
        }

        CaseFeedbackHistory history = createHistory(feedback, created ? "CREATE" : "UPDATE", userId, now);
        CaseFeedbackMessage message = null;
        if (StringUtils.hasText(feedback.getComment()) || hasFiles(files)) {
            message = createMessage(feedback, userId, "user", "normal",
                    StringUtils.hasText(feedback.getComment()) ? feedback.getComment() : "[提交了反馈附件]");
        } else if (!created) {
            message = createMessage(feedback, userId, "system", "system", "用户更新了评分和反馈内容");
        }
        saveAttachments(feedback.getId(), message == null ? history.getId() : null, message == null ? null : message.getId(), userId, files);
        notifyCounselor(feedback, created ? "FEEDBACK_SUBMITTED" : "FEEDBACK_UPDATED",
                created ? "收到新的案例反馈" : "用户更新了案例反馈",
                "案例 " + alertId + " 的反馈已" + (created ? "提交" : "更新"));
        return buildDetail(feedback, alert, userId, "user");
    }
    @Override
    public List<FeedbackSummaryVO> listStaffFeedbacks(String status, Integer overallScore, String keyword,
                                                      Long counselorId, LocalDate startDate, LocalDate endDate,
                                                      Long requesterId, String requesterRole) {
        List<CaseFeedback> feedbacks = loadAccessibleFeedbacks(requesterId, requesterRole, counselorId);
        Set<Long> alertIds = feedbacks.stream().map(CaseFeedback::getAlertId).collect(Collectors.toSet());
        Map<Long, AlertRecord> alertMap = alertIds.isEmpty() ? Collections.emptyMap()
                : alertRecordMapper.selectBatchIds(alertIds).stream()
                .collect(Collectors.toMap(AlertRecord::getId, a -> a, (a, b) -> a));
        Map<Long, User> userMap = userMap(feedbacks);
        Map<Long, String> counselorNames = counselorNameMap(feedbacks.stream()
                .map(CaseFeedback::getCounselorId).filter(Objects::nonNull).collect(Collectors.toSet()));

        return feedbacks.stream()
                .filter(f -> !StringUtils.hasText(status) || status.equals(f.getStatus()))
                .filter(f -> overallScore == null || overallScore.equals(f.getOverallScore()))
                .filter(f -> startDate == null || !f.getLastSubmittedAt().isBefore(startDate.atStartOfDay()))
                .filter(f -> endDate == null || !f.getLastSubmittedAt().isAfter(endDate.atTime(LocalTime.MAX)))
                .filter(f -> matchesKeyword(f, keyword, userMap.get(f.getUserId()), alertMap.get(f.getAlertId())))
                .sorted(Comparator
                        .comparingInt((CaseFeedback f) -> statusWeight(f.getStatus()))
                        .thenComparing(CaseFeedback::getOverallScore, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(CaseFeedback::getUpdateTime, Comparator.reverseOrder()))
                .map(f -> toSummary(f, alertMap.get(f.getAlertId()), userMap.get(f.getUserId()),
                        counselorNames.get(f.getCounselorId()), requesterRole))
                .collect(Collectors.toList());
    }

    @Override
    public FeedbackStatsVO getStaffStats(Long requesterId, String requesterRole) {
        List<CaseFeedback> feedbacks = loadAccessibleFeedbacks(requesterId, requesterRole, null);
        FeedbackStatsVO stats = new FeedbackStatsVO();
        stats.setTotal((long) feedbacks.size());
        stats.setPending(feedbacks.stream().filter(f -> "pending".equals(f.getStatus())).count());
        stats.setRead(feedbacks.stream().filter(f -> "read".equals(f.getStatus())).count());
        stats.setReplied(feedbacks.stream().filter(f -> "replied".equals(f.getStatus())).count());
        stats.setProcessed(feedbacks.stream().filter(f -> "processed".equals(f.getStatus())).count());
        stats.setAverageOverallScore(feedbacks.stream().filter(f -> f.getOverallScore() != null)
                .mapToInt(CaseFeedback::getOverallScore).average().orElse(0.0));
        return stats;
    }

    @Override
    public FeedbackDetailVO getFeedbackDetail(Long feedbackId, Long requesterId, String requesterRole) {
        CaseFeedback feedback = requireFeedback(feedbackId);
        AlertRecord alert = requireAlert(feedback.getAlertId());
        requireFeedbackAccess(feedback, alert, requesterId, requesterRole);
        return buildDetail(feedback, alert, requesterId, requesterRole);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeedbackDetailVO reply(Long feedbackId, Long requesterId, String requesterRole,
                                  String content, List<MultipartFile> files) {
        CaseFeedback feedback = requireFeedback(feedbackId);
        AlertRecord alert = requireAlert(feedback.getAlertId());
        requireFeedbackAccess(feedback, alert, requesterId, requesterRole);
        requireInteractive(alert);
        if (!StringUtils.hasText(content) && !hasFiles(files)) {
            throw new RuntimeException("回复内容或附件不能为空");
        }
        validateFiles(files);
        String normalizedRole = normalizeRole(requesterRole);
        CaseFeedbackMessage message = createMessage(feedback, requesterId, normalizedRole, "normal",
                StringUtils.hasText(content) ? content.trim() : "[发送了附件]");
        saveAttachments(feedback.getId(), null, message.getId(), requesterId, files);

        if ("user".equals(normalizedRole)) {
            feedback.setStatus("pending");
            feedback.setUpdateTime(LocalDateTime.now());
            feedbackMapper.updateById(feedback);
            notifyCounselor(feedback, "USER_REPLIED", "用户补充了反馈内容",
                    "案例 " + feedback.getAlertId() + " 有新的反馈消息");
        } else {
            feedback.setStatus("replied");
            feedback.setUpdateTime(LocalDateTime.now());
            feedbackMapper.updateById(feedback);
            markMessagesRead(feedbackId, "user");
            notifyUser(feedback, "COUNSELOR_REPLIED", "疏导师回复了你的反馈", "请进入案例反馈查看回复");
        }
        return buildDetail(feedback, alert, requesterId, requesterRole);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(Long feedbackId, Long requesterId, String requesterRole) {
        CaseFeedback feedback = requireFeedback(feedbackId);
        AlertRecord alert = requireAlert(feedback.getAlertId());
        requireFeedbackAccess(feedback, alert, requesterId, requesterRole);
        requireStaff(requesterRole);
        requireInteractive(alert);
        if ("pending".equals(feedback.getStatus())) {
            feedback.setStatus("read");
            feedback.setUpdateTime(LocalDateTime.now());
            feedbackMapper.updateById(feedback);
        }
        markMessagesRead(feedbackId, "user");
        markNotificationsRead(feedbackId, requesterId, normalizeRole(requesterRole));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markProcessed(Long feedbackId, Long requesterId, String requesterRole) {
        CaseFeedback feedback = requireFeedback(feedbackId);
        AlertRecord alert = requireAlert(feedback.getAlertId());
        requireFeedbackAccess(feedback, alert, requesterId, requesterRole);
        requireStaff(requesterRole);
        requireInteractive(alert);
        feedback.setStatus("processed");
        feedback.setUpdateTime(LocalDateTime.now());
        feedbackMapper.updateById(feedback);
        markMessagesRead(feedbackId, "user");
        markNotificationsRead(feedbackId, requesterId, normalizeRole(requesterRole));
    }
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transfer(Long feedbackId, Long adminId, FeedbackTransferRequest request) {
        User operator = userMapper.selectById(adminId);
        if (operator == null || !"admin".equalsIgnoreCase(operator.getRole())) {
            throw new ForbiddenException("仅管理员可转派案例");
        }
        CaseFeedback feedback = requireFeedback(feedbackId);
        AlertRecord alert = requireAlert(feedback.getAlertId());
        if (request == null || request.getTargetCounselorId() == null) {
            throw new RuntimeException("目标疏导师不能为空");
        }
        User target = userMapper.selectById(request.getTargetCounselorId());
        if (target == null || !"counselor".equalsIgnoreCase(target.getRole())) {
            throw new RuntimeException("目标用户不是有效疏导师");
        }

        Long previousCounselorId = alert.getAssignedCounselorId();
        alert.setAssignedCounselorId(target.getUserId());
        if ("pending".equals(alert.getStatus())) {
            alert.setStatus("processing");
            alert.setHandledAt(LocalDateTime.now());
        }
        alert.setUpdateTime(LocalDateTime.now());
        alertRecordMapper.updateById(alert);

        feedback.setCounselorId(target.getUserId());
        if (isCaseEditable(alert)) {
            feedback.setStatus("pending");
        }
        feedback.setUpdateTime(LocalDateTime.now());
        feedbackMapper.updateById(feedback);

        AlertTransferLog transferLog = new AlertTransferLog();
        transferLog.setAlertId(alert.getId());
        transferLog.setFeedbackId(feedback.getId());
        transferLog.setFromCounselorId(previousCounselorId);
        transferLog.setToCounselorId(target.getUserId());
        transferLog.setOperatorId(adminId);
        transferLog.setReason(normalizeText(request.getReason()));
        transferLog.setCreateTime(LocalDateTime.now());
        transferLogMapper.insert(transferLog);

        if (isCaseEditable(alert)) {
            createMessage(feedback, adminId, "system", "system",
                    "案例已转交给" + displayName(target));
        }
        notifyUser(feedback, "CASE_TRANSFERRED", "案例处理人已变更", "案例已转交给" + displayName(target));
        notifySpecificCounselor(feedback, target.getUserId(), "CASE_TRANSFERRED",
                "收到转派案例", "案例 " + alert.getId() + " 已转派给你");
    }

    @Override
    public List<CounselorVO> listCounselors() {
        return userMapper.selectList(new LambdaQueryWrapper<User>()
                        .eq(User::getRole, "counselor")
                        .eq(User::getStatus, true)
                        .orderByAsc(User::getNickname))
                .stream().map(user -> {
                    CounselorVO vo = new CounselorVO();
                    vo.setId(user.getUserId());
                    vo.setUsername(user.getUsername());
                    vo.setNickname(displayName(user));
                    return vo;
                }).collect(Collectors.toList());
    }

    @Override
    public List<FeedbackNotificationVO> listNotifications(Long userId, String role, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return notificationMapper.selectList(new LambdaQueryWrapper<CaseFeedbackNotification>()
                        .eq(CaseFeedbackNotification::getRecipientId, userId)
                        .eq(CaseFeedbackNotification::getRecipientRole, normalizeRole(role))
                        .orderByDesc(CaseFeedbackNotification::getCreateTime)
                        .last("LIMIT " + safeLimit))
                .stream().map(this::toNotificationVO).collect(Collectors.toList());
    }

    @Override
    public long unreadNotificationCount(Long userId, String role) {
        return notificationMapper.selectCount(new LambdaQueryWrapper<CaseFeedbackNotification>()
                .eq(CaseFeedbackNotification::getRecipientId, userId)
                .eq(CaseFeedbackNotification::getRecipientRole, normalizeRole(role))
                .eq(CaseFeedbackNotification::getIsRead, 0));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markNotificationRead(Long notificationId, Long userId, String role) {
        CaseFeedbackNotification notification = notificationMapper.selectById(notificationId);
        if (notification == null) {
            throw new RuntimeException("通知不存在");
        }
        if (!Objects.equals(notification.getRecipientId(), userId)
                || !normalizeRole(role).equals(notification.getRecipientRole())) {
            throw new ForbiddenException("无权操作该通知");
        }
        notification.setIsRead(1);
        notification.setReadAt(LocalDateTime.now());
        notificationMapper.updateById(notification);
    }

    @Override
    public CaseFeedbackAttachment getAttachmentForDownload(Long attachmentId, Long requesterId, String requesterRole) {
        CaseFeedbackAttachment attachment = attachmentMapper.selectById(attachmentId);
        if (attachment == null) {
            throw new RuntimeException("附件不存在");
        }
        CaseFeedback feedback = requireFeedback(attachment.getFeedbackId());
        AlertRecord alert = requireAlert(feedback.getAlertId());
        requireFeedbackAccess(feedback, alert, requesterId, requesterRole);
        Path file = PRIVATE_UPLOAD_ROOT.resolve(attachment.getStoragePath()).normalize();
        if (!file.startsWith(PRIVATE_UPLOAD_ROOT) || !Files.exists(file)) {
            throw new RuntimeException("附件文件不存在");
        }
        return attachment;
    }
    private FeedbackDetailVO buildDetail(CaseFeedback feedback, AlertRecord alert,
                                         Long requesterId, String requesterRole) {
        FeedbackDetailVO vo = new FeedbackDetailVO();
        vo.setId(feedback.getId());
        vo.setAlertId(feedback.getAlertId());
        if ("admin".equalsIgnoreCase(requesterRole) || "user".equalsIgnoreCase(requesterRole)) {
            vo.setUserCode(maskUserCode(feedback.getUserId()));
        } else {
            vo.setAnonymousUserLabel("匿名来访者");
        }
        vo.setCounselorId(feedback.getCounselorId());
        vo.setCounselorName(displayName(userMapper.selectById(feedback.getCounselorId())));
        vo.setOverallScore(feedback.getOverallScore());
        vo.setResponseSpeedScore(feedback.getResponseSpeedScore());
        vo.setProfessionalismScore(feedback.getProfessionalismScore());
        vo.setCommunicationScore(feedback.getCommunicationScore());
        vo.setHelpfulnessScore(feedback.getHelpfulnessScore());
        vo.setComment(feedback.getComment());
        vo.setStatus(feedback.getStatus());
        vo.setVersion(feedback.getVersion());
        vo.setEditable("user".equalsIgnoreCase(requesterRole) && isCaseEditable(alert));
        vo.setLocked(isCaseReadOnly(alert));
        vo.setLockTime(calculateLockTime(alert));
        vo.setFirstSubmittedAt(feedback.getFirstSubmittedAt());
        vo.setLastSubmittedAt(feedback.getLastSubmittedAt());
        vo.setAlertStatus(alert.getStatus());
        vo.setAlertClosedAt(alert.getClosedAt());

        List<CaseFeedbackHistory> histories = historyMapper.selectList(new LambdaQueryWrapper<CaseFeedbackHistory>()
                .eq(CaseFeedbackHistory::getFeedbackId, feedback.getId())
                .orderByDesc(CaseFeedbackHistory::getVersion));
        List<CaseFeedbackMessage> messages = messageMapper.selectList(new LambdaQueryWrapper<CaseFeedbackMessage>()
                .eq(CaseFeedbackMessage::getFeedbackId, feedback.getId())
                .orderByAsc(CaseFeedbackMessage::getCreateTime));
        List<CaseFeedbackAttachment> attachments = attachmentMapper.selectList(
                new LambdaQueryWrapper<CaseFeedbackAttachment>()
                        .eq(CaseFeedbackAttachment::getFeedbackId, feedback.getId())
                        .orderByAsc(CaseFeedbackAttachment::getCreateTime));

        Map<Long, List<FeedbackAttachmentVO>> historyAttachments = attachments.stream()
                .filter(a -> a.getHistoryId() != null)
                .collect(Collectors.groupingBy(CaseFeedbackAttachment::getHistoryId,
                        Collectors.mapping(this::toAttachmentVO, Collectors.toList())));
        Map<Long, List<FeedbackAttachmentVO>> messageAttachments = attachments.stream()
                .filter(a -> a.getMessageId() != null)
                .collect(Collectors.groupingBy(CaseFeedbackAttachment::getMessageId,
                        Collectors.mapping(this::toAttachmentVO, Collectors.toList())));

        vo.setHistory(histories.stream().map(h -> {
            FeedbackHistoryVO hv = new FeedbackHistoryVO();
            hv.setId(h.getId());
            hv.setVersion(h.getVersion());
            hv.setOverallScore(h.getOverallScore());
            hv.setResponseSpeedScore(h.getResponseSpeedScore());
            hv.setProfessionalismScore(h.getProfessionalismScore());
            hv.setCommunicationScore(h.getCommunicationScore());
            hv.setHelpfulnessScore(h.getHelpfulnessScore());
            hv.setComment(h.getComment());
            hv.setChangeType(h.getChangeType());
            hv.setCreateTime(h.getCreateTime());
            hv.setAttachments(historyAttachments.getOrDefault(h.getId(), Collections.emptyList()));
            return hv;
        }).collect(Collectors.toList()));
        vo.setMessages(messages.stream().map(m -> toMessageVO(m, requesterRole,
                messageAttachments.getOrDefault(m.getId(), Collections.emptyList()))).collect(Collectors.toList()));
        return vo;
    }

    private FeedbackDetailVO emptyDetail(AlertRecord alert, Long userId) {
        FeedbackDetailVO vo = new FeedbackDetailVO();
        vo.setAlertId(alert.getId());
        vo.setUserCode(maskUserCode(userId));
        vo.setCounselorId(alert.getAssignedCounselorId());
        vo.setCounselorName(displayName(userMapper.selectById(alert.getAssignedCounselorId())));
        vo.setEditable(isCaseEditable(alert));
        vo.setLocked(isCaseReadOnly(alert));
        vo.setLockTime(calculateLockTime(alert));
        vo.setAlertStatus(alert.getStatus());
        vo.setAlertClosedAt(alert.getClosedAt());
        vo.setHistory(Collections.emptyList());
        vo.setMessages(Collections.emptyList());
        return vo;
    }

    private CaseFeedbackHistory createHistory(CaseFeedback feedback, String changeType,
                                               Long changedBy, LocalDateTime now) {
        CaseFeedbackHistory history = new CaseFeedbackHistory();
        history.setFeedbackId(feedback.getId());
        history.setVersion(feedback.getVersion());
        history.setOverallScore(feedback.getOverallScore());
        history.setResponseSpeedScore(feedback.getResponseSpeedScore());
        history.setProfessionalismScore(feedback.getProfessionalismScore());
        history.setCommunicationScore(feedback.getCommunicationScore());
        history.setHelpfulnessScore(feedback.getHelpfulnessScore());
        history.setComment(feedback.getComment());
        history.setChangeType(changeType);
        history.setChangedBy(changedBy);
        history.setCreateTime(now);
        historyMapper.insert(history);
        return history;
    }

    private CaseFeedbackMessage createMessage(CaseFeedback feedback, Long senderId, String senderRole,
                                              String messageType, String content) {
        CaseFeedbackMessage message = new CaseFeedbackMessage();
        message.setFeedbackId(feedback.getId());
        message.setAlertId(feedback.getAlertId());
        message.setSenderId(senderId);
        message.setSenderRole(senderRole);
        message.setMessageType(messageType);
        message.setContent("system".equals(messageType) ? null : AESUtil.encrypt(content));
        message.setIsRead(0);
        message.setCreateTime(LocalDateTime.now());
        messageMapper.insert(message);
        return message;
    }
    private void saveAttachments(Long feedbackId, Long historyId, Long messageId,
                                 Long uploaderId, List<MultipartFile> files) {
        if (!hasFiles(files)) {
            return;
        }
        try {
            Path feedbackDir = PRIVATE_UPLOAD_ROOT.resolve("feedback")
                    .resolve(String.valueOf(feedbackId)).normalize();
            Files.createDirectories(feedbackDir);
            for (MultipartFile file : files) {
                if (file == null || file.isEmpty()) {
                    continue;
                }
                String originalName = safeOriginalName(file.getOriginalFilename());
                String extension = extensionOf(originalName);
                String storedName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
                Path target = feedbackDir.resolve(storedName).normalize();
                if (!target.startsWith(feedbackDir)) {
                    throw new RuntimeException("非法附件路径");
                }

                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream input = file.getInputStream();
                     DigestInputStream digestInput = new DigestInputStream(input, digest)) {
                    Files.copy(digestInput, target, StandardCopyOption.REPLACE_EXISTING);
                }

                CaseFeedbackAttachment attachment = new CaseFeedbackAttachment();
                attachment.setFeedbackId(feedbackId);
                attachment.setHistoryId(historyId);
                attachment.setMessageId(messageId);
                attachment.setUploaderId(uploaderId);
                attachment.setOriginalName(originalName);
                attachment.setStoredName(storedName);
                attachment.setStoragePath(PRIVATE_UPLOAD_ROOT.relativize(target).toString().replace('\\', '/'));
                attachment.setContentType(file.getContentType());
                attachment.setFileSize(file.getSize());
                attachment.setSha256(HexFormat.of().formatHex(digest.digest()));
                attachment.setCreateTime(LocalDateTime.now());
                attachmentMapper.insert(attachment);
            }
        } catch (Exception e) {
            throw new RuntimeException("附件保存失败: " + e.getMessage(), e);
        }
    }

    private void validateFiles(List<MultipartFile> files) {
        if (!hasFiles(files)) {
            return;
        }
        if (files.size() > MAX_FILES_PER_MESSAGE) {
            throw new RuntimeException("每条消息最多上传5个附件");
        }
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            if (file.getSize() > MAX_FILE_SIZE) {
                throw new RuntimeException("单个附件不能超过10MB");
            }
            String originalName = safeOriginalName(file.getOriginalFilename());
            String extension = extensionOf(originalName);
            if (!ALLOWED_EXTENSIONS.contains(extension)) {
                throw new RuntimeException("不支持的附件类型: " + extension);
            }
            String contentType = file.getContentType();
            if (StringUtils.hasText(contentType) && !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
                throw new RuntimeException("附件 MIME 类型不受支持");
            }
        }
    }

    private void validateScores(FeedbackSubmitRequest request) {
        if (request == null || !isValidScore(request.getOverallScore())
                || !isValidScore(request.getResponseSpeedScore())
                || !isValidScore(request.getProfessionalismScore())
                || !isValidScore(request.getCommunicationScore())
                || !isValidScore(request.getHelpfulnessScore())) {
            throw new RuntimeException("所有评分项都必须为1到5星");
        }
    }

    private boolean isValidScore(Integer score) {
        return score != null && score >= 1 && score <= 5;
    }

    private void requireFeedbackSubmissionAllowed(AlertRecord alert) {
        if (alert.getAssignedCounselorId() == null || "pending".equals(alert.getStatus())) {
            throw new RuntimeException("该案例尚未接警，暂不能提交反馈");
        }
        if (!"processing".equals(alert.getStatus()) && !"closed".equals(alert.getStatus())) {
            throw new RuntimeException("当前案例状态不允许提交反馈");
        }
        if (isCaseReadOnly(alert)) {
            throw new RuntimeException("案例已结案超过30天，反馈已锁定");
        }
    }

    private void requireInteractive(AlertRecord alert) {
        if (!isCaseEditable(alert)) {
            throw new RuntimeException("该反馈已锁定，不能再发送内容");
        }
    }

    private boolean isCaseEditable(AlertRecord alert) {
        return alert != null
                && alert.getAssignedCounselorId() != null
                && ("processing".equals(alert.getStatus()) || "closed".equals(alert.getStatus()))
                && !isCaseReadOnly(alert);
    }

    private boolean isCaseReadOnly(AlertRecord alert) {
        if (alert == null || "ignored".equals(alert.getStatus())) {
            return true;
        }
        if (!"closed".equals(alert.getStatus())) {
            return false;
        }
        LocalDateTime lockTime = calculateLockTime(alert);
        return lockTime != null && !LocalDateTime.now().isBefore(lockTime);
    }

    private LocalDateTime calculateLockTime(AlertRecord alert) {
        if (alert == null || !"closed".equals(alert.getStatus())) {
            return null;
        }
        LocalDateTime closedAt = alert.getClosedAt() != null ? alert.getClosedAt() : alert.getUpdateTime();
        return closedAt == null ? null : closedAt.plusDays(FEEDBACK_LOCK_DAYS);
    }
    private void requireFeedbackAccess(CaseFeedback feedback, AlertRecord alert,
                                       Long requesterId, String requesterRole) {
        String role = normalizeRole(requesterRole);
        if ("admin".equals(role)) {
            return;
        }
        if ("user".equals(role) && Objects.equals(feedback.getUserId(), requesterId)) {
            return;
        }
        if ("counselor".equals(role) && Objects.equals(alert.getAssignedCounselorId(), requesterId)) {
            return;
        }
        throw new ForbiddenException("无权访问该案例反馈");
    }

    private void requireStaff(String role) {
        String normalized = normalizeRole(role);
        if (!"counselor".equals(normalized) && !"admin".equals(normalized)) {
            throw new ForbiddenException("仅疏导师或管理员可执行该操作");
        }
    }

    private List<CaseFeedback> loadAccessibleFeedbacks(Long requesterId, String role, Long counselorId) {
        LambdaQueryWrapper<CaseFeedback> wrapper = new LambdaQueryWrapper<>();
        if ("counselor".equalsIgnoreCase(role)) {
            wrapper.eq(CaseFeedback::getCounselorId, requesterId);
        } else if (counselorId != null) {
            wrapper.eq(CaseFeedback::getCounselorId, counselorId);
        }
        wrapper.orderByDesc(CaseFeedback::getUpdateTime);
        return feedbackMapper.selectList(wrapper);
    }

    private boolean matchesKeyword(CaseFeedback feedback, String keyword, User user, AlertRecord alert) {
        if (!StringUtils.hasText(keyword)) {
            return true;
        }
        String value = keyword.trim().toLowerCase(Locale.ROOT);
        return String.valueOf(feedback.getAlertId()).contains(value)
                || (feedback.getComment() != null && feedback.getComment().toLowerCase(Locale.ROOT).contains(value))
                || (user != null && maskUserCode(user.getUserId()).toLowerCase(Locale.ROOT).contains(value))
                || (user != null && displayName(user).toLowerCase(Locale.ROOT).contains(value))
                || (alert != null && alert.getRiskKeywords() != null
                    && alert.getRiskKeywords().toLowerCase(Locale.ROOT).contains(value));
    }

    private int statusWeight(String status) {
        if ("pending".equals(status)) return 0;
        if ("read".equals(status)) return 1;
        if ("replied".equals(status)) return 2;
        if ("processed".equals(status)) return 3;
        return 4;
    }

    private CaseFeedback findByAlertId(Long alertId) {
        return feedbackMapper.selectOne(new LambdaQueryWrapper<CaseFeedback>()
                .eq(CaseFeedback::getAlertId, alertId).last("LIMIT 1"));
    }

    private CaseFeedback requireFeedback(Long feedbackId) {
        CaseFeedback feedback = feedbackMapper.selectById(feedbackId);
        if (feedback == null) {
            throw new RuntimeException("案例反馈不存在");
        }
        return feedback;
    }

    private AlertRecord requireAlert(Long alertId) {
        AlertRecord alert = alertRecordMapper.selectById(alertId);
        if (alert == null) {
            throw new RuntimeException("预警案例不存在");
        }
        return alert;
    }

    private FeedbackSummaryVO toSummary(CaseFeedback feedback, AlertRecord alert, User user,
                                        String counselorName, String requesterRole) {
        FeedbackSummaryVO vo = new FeedbackSummaryVO();
        vo.setId(feedback.getId());
        vo.setAlertId(feedback.getAlertId());
        if ("admin".equalsIgnoreCase(requesterRole)) {
            vo.setUserCode(maskUserCode(feedback.getUserId()));
        } else {
            vo.setAnonymousUserLabel("匿名来访者");
        }
        vo.setCounselorId(feedback.getCounselorId());
        vo.setCounselorName(counselorName);
        vo.setOverallScore(feedback.getOverallScore());
        vo.setResponseSpeedScore(feedback.getResponseSpeedScore());
        vo.setProfessionalismScore(feedback.getProfessionalismScore());
        vo.setCommunicationScore(feedback.getCommunicationScore());
        vo.setHelpfulnessScore(feedback.getHelpfulnessScore());
        vo.setComment(feedback.getComment());
        vo.setStatus(feedback.getStatus());
        vo.setVersion(feedback.getVersion());
        vo.setLocked(isCaseReadOnly(alert));
        vo.setFirstSubmittedAt(feedback.getFirstSubmittedAt());
        vo.setLastSubmittedAt(feedback.getLastSubmittedAt());
        vo.setUpdateTime(feedback.getUpdateTime());
        return vo;
    }

    private FeedbackMessageVO toMessageVO(CaseFeedbackMessage message, String requesterRole,
                                          List<FeedbackAttachmentVO> attachments) {
        FeedbackMessageVO vo = new FeedbackMessageVO();
        vo.setId(message.getId());
        vo.setSenderRole(message.getSenderRole());
        vo.setMessageType(message.getMessageType());
        vo.setContent("system".equals(message.getMessageType())
                ? message.getContent() : AESUtil.decrypt(message.getContent()));
        vo.setCreateTime(message.getCreateTime());
        vo.setAttachments(attachments);
        vo.setSenderName(resolveSenderName(message, requesterRole));
        return vo;
    }

    private String resolveSenderName(CaseFeedbackMessage message, String requesterRole) {
        if ("system".equals(message.getSenderRole())) {
            return "系统";
        }
        if ("user".equals(message.getSenderRole())) {
            return "counselor".equalsIgnoreCase(requesterRole) ? "匿名来访者" : "我";
        }
        if (message.getSenderId() == null) {
            return "工作人员";
        }
        User sender = userMapper.selectById(message.getSenderId());
        if (sender == null) {
            return "工作人员";
        }
        if ("admin".equalsIgnoreCase(requesterRole)) {
            return displayName(sender);
        }
        return displayName(sender);
    }

    private FeedbackAttachmentVO toAttachmentVO(CaseFeedbackAttachment attachment) {
        FeedbackAttachmentVO vo = new FeedbackAttachmentVO();
        vo.setId(attachment.getId());
        vo.setOriginalName(attachment.getOriginalName());
        vo.setContentType(attachment.getContentType());
        vo.setFileSize(attachment.getFileSize());
        vo.setCreateTime(attachment.getCreateTime());
        vo.setDownloadUrl("/api/case-feedback/attachments/" + attachment.getId() + "/download");
        return vo;
    }

    private FeedbackNotificationVO toNotificationVO(CaseFeedbackNotification notification) {
        FeedbackNotificationVO vo = new FeedbackNotificationVO();
        vo.setId(notification.getId());
        vo.setFeedbackId(notification.getFeedbackId());
        vo.setAlertId(notification.getAlertId());
        vo.setType(notification.getType());
        vo.setTitle(notification.getTitle());
        vo.setContent(notification.getContent());
        vo.setIsRead(notification.getIsRead() != null && notification.getIsRead() == 1);
        vo.setCreateTime(notification.getCreateTime());
        return vo;
    }
    private void notifyCounselor(CaseFeedback feedback, String type, String title, String content) {
        if (feedback.getCounselorId() != null) {
            notifySpecificCounselor(feedback, feedback.getCounselorId(), type, title, content);
        }
    }

    private void notifySpecificCounselor(CaseFeedback feedback, Long counselorId,
                                         String type, String title, String content) {
        createNotification(feedback, counselorId, "counselor", type, title, content);
    }

    private void notifyUser(CaseFeedback feedback, String type, String title, String content) {
        createNotification(feedback, feedback.getUserId(), "user", type, title, content);
    }

    private void createNotification(CaseFeedback feedback, Long recipientId, String role,
                                    String type, String title, String content) {
        CaseFeedbackNotification notification = new CaseFeedbackNotification();
        notification.setFeedbackId(feedback.getId());
        notification.setAlertId(feedback.getAlertId());
        notification.setRecipientId(recipientId);
        notification.setRecipientRole(role);
        notification.setType(type);
        notification.setTitle(title);
        notification.setContent(truncate(content, 500));
        notification.setIsRead(0);
        notification.setCreateTime(LocalDateTime.now());
        notificationMapper.insert(notification);
    }

    private void markMessagesRead(Long feedbackId, String senderRole) {
        List<CaseFeedbackMessage> unread = messageMapper.selectList(new LambdaQueryWrapper<CaseFeedbackMessage>()
                .eq(CaseFeedbackMessage::getFeedbackId, feedbackId)
                .eq(CaseFeedbackMessage::getSenderRole, senderRole)
                .eq(CaseFeedbackMessage::getIsRead, 0));
        for (CaseFeedbackMessage message : unread) {
            message.setIsRead(1);
            message.setReadAt(LocalDateTime.now());
            messageMapper.updateById(message);
        }
    }

    private void markNotificationsRead(Long feedbackId, Long recipientId, String role) {
        List<CaseFeedbackNotification> unread = notificationMapper.selectList(
                new LambdaQueryWrapper<CaseFeedbackNotification>()
                        .eq(CaseFeedbackNotification::getFeedbackId, feedbackId)
                        .eq(CaseFeedbackNotification::getRecipientId, recipientId)
                        .eq(CaseFeedbackNotification::getRecipientRole, role)
                        .eq(CaseFeedbackNotification::getIsRead, 0));
        for (CaseFeedbackNotification notification : unread) {
            notification.setIsRead(1);
            notification.setReadAt(LocalDateTime.now());
            notificationMapper.updateById(notification);
        }
    }

    private Map<Long, User> userMap(List<CaseFeedback> feedbacks) {
        Set<Long> ids = feedbacks.stream().map(CaseFeedback::getUserId).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(User::getUserId, u -> u, (a, b) -> a));
    }

    private Map<Long, String> counselorNameMap(Set<Long> counselorIds) {
        if (counselorIds == null || counselorIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return userMapper.selectBatchIds(counselorIds).stream()
                .collect(Collectors.toMap(User::getUserId, this::displayName, (a, b) -> a));
    }

    private String normalizeRole(String role) {
        if (!StringUtils.hasText(role)) {
            return "user";
        }
        String normalized = role.trim().toLowerCase(Locale.ROOT);
        return "admin".equals(normalized) || "counselor".equals(normalized) ? normalized : "user";
    }

    private String maskUserCode(Long userId) {
        return userId == null ? "U------" : "U" + String.format("%06d", userId);
    }

    private String displayName(User user) {
        if (user == null) {
            return "未分配";
        }
        return StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername();
    }

    private boolean hasFiles(List<MultipartFile> files) {
        return files != null && files.stream().anyMatch(file -> file != null && !file.isEmpty());
    }

    private String safeOriginalName(String originalName) {
        if (!StringUtils.hasText(originalName)) {
            return "attachment";
        }
        String name = originalName.replace("\\", "/");
        name = name.substring(name.lastIndexOf('/') + 1).replace("\r", "").replace("\n", "");
        return truncate(name, 255);
    }

    private String extensionOf(String filename) {
        int index = filename.lastIndexOf('.');
        return index < 0 || index == filename.length() - 1
                ? "" : filename.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    private String normalizeText(String text) {
        return StringUtils.hasText(text) ? text.trim() : null;
    }

    private String truncate(String text, int maxLength) {
        return text == null || text.length() <= maxLength ? text : text.substring(0, maxLength);
    }
}