package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 管理端账号详情。 */
@Data
public class AdminUserDetailVO {

    private Long id;
    private String username;
    private String nickname;
    private String role;
    private Integer status;
    private String phone;
    private String email;
    private String avatar;
    private List<String> specialties;
    private LocalDateTime lastLoginTime;
    private LocalDateTime createTime;
    private Long alertCount;
    private Long assignedAlertCount;
    private Long closedAlertCount;
    private Long assessmentCount;
    private Long checkinCount;
    private Long conversationCount;
    private Double averageFeedbackScore;
}
