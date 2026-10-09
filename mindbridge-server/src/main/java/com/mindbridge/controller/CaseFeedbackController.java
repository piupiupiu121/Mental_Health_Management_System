package com.mindbridge.controller;

import com.mindbridge.dto.FeedbackSubmitRequest;
import com.mindbridge.dto.FeedbackTransferRequest;
import com.mindbridge.entity.CaseFeedbackAttachment;
import com.mindbridge.exception.ForbiddenException;
import com.mindbridge.service.CaseFeedbackService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.vo.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

/** 用户与疏导师共用的案例反馈接口。 */
@RestController
@RequestMapping("/api/case-feedback")
public class CaseFeedbackController {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private CaseFeedbackService feedbackService;

    @GetMapping("/user/cases")
    public Result<List<FeedbackCaseVO>> userCases(HttpServletRequest request) {
        CurrentUser user = requireRole(request, "user");
        return Result.success(feedbackService.listUserCases(user.id()));
    }

    @GetMapping("/alert/{alertId}")
    public Result<FeedbackDetailVO> userCaseDetail(@PathVariable Long alertId, HttpServletRequest request) {
        CurrentUser user = requireRole(request, "user");
        return Result.success(feedbackService.getUserCaseDetail(alertId, user.id()));
    }

    @PostMapping(value = "/alert/{alertId}/submit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<FeedbackDetailVO> submit(@PathVariable Long alertId,
                                           @Valid @ModelAttribute FeedbackSubmitRequest body,
                                           @RequestParam(value = "files", required = false) List<MultipartFile> files,
                                           HttpServletRequest request) {
        CurrentUser user = requireRole(request, "user");
        return Result.success(feedbackService.submitFeedback(alertId, user.id(), body, safeFiles(files)));
    }

    @GetMapping("/list")
    public Result<List<FeedbackSummaryVO>> list(@RequestParam(required = false) String status,
                                                @RequestParam(required = false) Integer overallScore,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) Long counselorId,
                                                @RequestParam(required = false) String startDate,
                                                @RequestParam(required = false) String endDate,
                                                HttpServletRequest request) {
        CurrentUser user = requireStaff(request);
        return Result.success(feedbackService.listStaffFeedbacks(status, overallScore, keyword,
                counselorId, parseDate(startDate), parseDate(endDate), user.id(), user.role()));
    }

    @GetMapping("/stats")
    public Result<FeedbackStatsVO> stats(HttpServletRequest request) {
        CurrentUser user = requireStaff(request);
        return Result.success(feedbackService.getStaffStats(user.id(), user.role()));
    }

    @GetMapping("/{feedbackId}")
    public Result<FeedbackDetailVO> detail(@PathVariable Long feedbackId, HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        return Result.success(feedbackService.getFeedbackDetail(feedbackId, user.id(), user.role()));
    }

    @PostMapping(value = "/{feedbackId}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<FeedbackDetailVO> reply(@PathVariable Long feedbackId,
                                          @RequestParam(value = "content", required = false) String content,
                                          @RequestParam(value = "files", required = false) List<MultipartFile> files,
                                          HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        return Result.success(feedbackService.reply(feedbackId, user.id(), user.role(),
                content, safeFiles(files)));
    }

    @PostMapping("/{feedbackId}/read")
    public Result<Void> markRead(@PathVariable Long feedbackId, HttpServletRequest request) {
        CurrentUser user = requireStaff(request);
        feedbackService.markRead(feedbackId, user.id(), user.role());
        return Result.success();
    }

    @PostMapping("/{feedbackId}/process")
    public Result<Void> markProcessed(@PathVariable Long feedbackId, HttpServletRequest request) {
        CurrentUser user = requireStaff(request);
        feedbackService.markProcessed(feedbackId, user.id(), user.role());
        return Result.success();
    }

    @PostMapping("/{feedbackId}/transfer")
    public Result<Void> transfer(@PathVariable Long feedbackId,
                                 @Valid @RequestBody FeedbackTransferRequest body,
                                 HttpServletRequest request) {
        CurrentUser user = requireRole(request, "admin");
        feedbackService.transfer(feedbackId, user.id(), body);
        return Result.success();
    }

    @GetMapping("/counselors")
    public Result<List<CounselorVO>> counselors(HttpServletRequest request) {
        requireRole(request, "admin");
        return Result.success(feedbackService.listCounselors());
    }

    @GetMapping("/notifications/list")
    public Result<List<FeedbackNotificationVO>> notifications(
            @RequestParam(defaultValue = "30") int limit, HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        return Result.success(feedbackService.listNotifications(user.id(), user.role(), limit));
    }

    @GetMapping("/notifications/unread-count")
    public Result<UnreadCountVO> unreadCount(HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        return Result.success(new UnreadCountVO(Math.toIntExact(feedbackService.unreadNotificationCount(user.id(), user.role()))));
    }

    @PutMapping("/notifications/{notificationId}/read")
    public Result<Void> readNotification(@PathVariable Long notificationId, HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        feedbackService.markNotificationRead(notificationId, user.id(), user.role());
        return Result.success();
    }

    @GetMapping("/attachments/{attachmentId}/download")
    public ResponseEntity<Resource> download(@PathVariable Long attachmentId, HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        CaseFeedbackAttachment attachment = feedbackService.getAttachmentForDownload(
                attachmentId, user.id(), user.role());
        Path root = Paths.get("private_feedback_uploads").toAbsolutePath().normalize();
        Path file = root.resolve(attachment.getStoragePath()).normalize();
        if (!file.startsWith(root)) {
            throw new ForbiddenException("非法附件路径");
        }
        Resource resource = new FileSystemResource(file);
        String encodedName = URLEncoder.encode(attachment.getOriginalName(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        MediaType mediaType;
        try {
            mediaType = StringUtils.hasText(attachment.getContentType())
                    ? MediaType.parseMediaType(attachment.getContentType()) : MediaType.APPLICATION_OCTET_STREAM;
        } catch (Exception e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename*=UTF-8''" + encodedName)
                .body(resource);
    }

    private List<MultipartFile> safeFiles(List<MultipartFile> files) {
        return files == null ? Collections.emptyList() : files;
    }

    private LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new RuntimeException("日期格式应为 yyyy-MM-dd");
        }
    }

    private CurrentUser requireStaff(HttpServletRequest request) {
        CurrentUser user = currentUser(request);
        if (!"counselor".equals(user.role()) && !"admin".equals(user.role())) {
            throw new ForbiddenException("仅疏导师或管理员可访问");
        }
        return user;
    }

    private CurrentUser requireRole(HttpServletRequest request, String role) {
        CurrentUser user = currentUser(request);
        if (!role.equalsIgnoreCase(user.role())) {
            throw new ForbiddenException("当前角色无权访问");
        }
        return user;
    }

    private CurrentUser currentUser(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (!StringUtils.hasText(bearerToken) || !bearerToken.startsWith("Bearer ")) {
            throw new RuntimeException("未登录");
        }
        String token = bearerToken.substring(7);
        return new CurrentUser(jwtUtil.getUserIdFromToken(token), jwtUtil.getRoleFromToken(token));
    }

    private record CurrentUser(Long id, String role) {
    }
}