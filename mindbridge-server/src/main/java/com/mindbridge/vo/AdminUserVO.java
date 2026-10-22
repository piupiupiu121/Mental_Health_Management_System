package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 管理端账号列表项。 */
@Data
public class AdminUserVO {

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
    private Long assignedAlertCount;
    private Long closedAlertCount;
    private Double averageFeedbackScore;
}
