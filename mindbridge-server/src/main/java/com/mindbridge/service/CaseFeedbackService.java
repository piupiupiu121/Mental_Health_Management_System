package com.mindbridge.service;

import com.mindbridge.dto.FeedbackSubmitRequest;
import com.mindbridge.dto.FeedbackTransferRequest;
import com.mindbridge.entity.CaseFeedbackAttachment;
import com.mindbridge.vo.CounselorVO;
import com.mindbridge.vo.FeedbackCaseVO;
import com.mindbridge.vo.FeedbackDetailVO;
import com.mindbridge.vo.FeedbackNotificationVO;
import com.mindbridge.vo.FeedbackStatsVO;
import com.mindbridge.vo.FeedbackSummaryVO;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

/** 案例反馈业务接口。 */
public interface CaseFeedbackService {

    List<FeedbackCaseVO> listUserCases(Long userId);

    FeedbackDetailVO getUserCaseDetail(Long alertId, Long userId);

    FeedbackDetailVO submitFeedback(Long alertId, Long userId, FeedbackSubmitRequest request,
                                    List<MultipartFile> files);

    List<FeedbackSummaryVO> listStaffFeedbacks(String status, Integer overallScore, String keyword,
                                               Long counselorId, LocalDate startDate, LocalDate endDate,
                                               Long requesterId, String requesterRole);

    FeedbackStatsVO getStaffStats(Long requesterId, String requesterRole);

    FeedbackDetailVO getFeedbackDetail(Long feedbackId, Long requesterId, String requesterRole);

    FeedbackDetailVO reply(Long feedbackId, Long requesterId, String requesterRole,
                           String content, List<MultipartFile> files);

    void markRead(Long feedbackId, Long requesterId, String requesterRole);

    void markProcessed(Long feedbackId, Long requesterId, String requesterRole);

    void transfer(Long feedbackId, Long adminId, FeedbackTransferRequest request);

    List<CounselorVO> listCounselors();

    List<FeedbackNotificationVO> listNotifications(Long userId, String role, int limit);

    long unreadNotificationCount(Long userId, String role);

    void markNotificationRead(Long notificationId, Long userId, String role);

    CaseFeedbackAttachment getAttachmentForDownload(Long attachmentId, Long requesterId, String requesterRole);
}