package com.mindbridge.service;

import com.mindbridge.dto.AdminCreateCounselorRequest;
import com.mindbridge.dto.AdminUpdateUserRequest;
import com.mindbridge.vo.AdminUserDetailVO;
import com.mindbridge.vo.AdminUserVO;
import com.mindbridge.vo.PageResult;

/** 管理端账号管理服务。 */
public interface AdminUserService {

    PageResult<AdminUserVO> listUsers(String role, Integer status, String keyword, int page, int size);

    AdminUserDetailVO getUserDetail(Long userId);

    PageResult<AdminUserVO> listCounselors(String keyword, Integer status, int page, int size);

    Long createCounselor(AdminCreateCounselorRequest request);

    void updateProfile(Long userId, AdminUpdateUserRequest request);

    void updateStatus(Long userId, Integer status, Long operatorId);

    String resetPassword(Long userId);
}