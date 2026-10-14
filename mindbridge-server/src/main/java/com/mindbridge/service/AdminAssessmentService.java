package com.mindbridge.service;

import com.mindbridge.dto.AdminAssessmentQuestionRequest;
import com.mindbridge.vo.AdminAssessmentQuestionVO;
import com.mindbridge.vo.PageResult;

/** 管理端测评题目服务。 */
public interface AdminAssessmentService {
    PageResult<AdminAssessmentQuestionVO> list(String scaleType, Integer status, String keyword, int page, int size);
    AdminAssessmentQuestionVO detail(Long id);
    Long create(AdminAssessmentQuestionRequest request);
    void update(Long id, AdminAssessmentQuestionRequest request);
    void updateStatus(Long id, Integer status);
}