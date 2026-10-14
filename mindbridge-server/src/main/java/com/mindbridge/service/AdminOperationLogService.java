package com.mindbridge.service;

import com.mindbridge.vo.AdminOperationLogVO;
import com.mindbridge.vo.PageResult;

import java.time.LocalDate;

/** 管理端操作日志服务。 */
public interface AdminOperationLogService {

    void record(Long adminId, String module, String action, String targetType,
                Long targetId, String summary, String ip, String userAgent,
                boolean success, String errorMessage);

    PageResult<AdminOperationLogVO> list(String module, String action, Long adminId,
                                         LocalDate startDate, LocalDate endDate,
                                         int page, int size);
}