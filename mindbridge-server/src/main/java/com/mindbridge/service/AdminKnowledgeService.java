package com.mindbridge.service;

import com.mindbridge.dto.AdminKnowledgeRequest;
import com.mindbridge.vo.AdminKnowledgeSyncVO;
import com.mindbridge.vo.AdminKnowledgeVO;
import com.mindbridge.vo.PageResult;

/** 管理端知识库服务。 */
public interface AdminKnowledgeService {
    PageResult<AdminKnowledgeVO> list(String category, String status, String keyword, int page, int size);
    AdminKnowledgeVO detail(Long id);
    Long create(AdminKnowledgeRequest request);
    void update(Long id, AdminKnowledgeRequest request);
    void updateStatus(Long id, String status);
    String syncOne(Long id);
    AdminKnowledgeSyncVO syncAll();
}