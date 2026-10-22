package com.mindbridge.service;

import com.mindbridge.vo.AdminAlertDetailVO;
import com.mindbridge.vo.AdminAlertStatsVO;
import com.mindbridge.vo.AdminAlertVO;
import com.mindbridge.vo.AlertQualityStatsVO;
import com.mindbridge.vo.PageResult;
import com.mindbridge.vo.ShadowEvaluationVO;

import java.time.LocalDate;

/** 管理端预警监管与案例调度服务。 */
public interface AdminAlertService {

    PageResult<AdminAlertVO> list(String riskLevel, String status, Long counselorId, String keyword,
                                  LocalDate startDate, LocalDate endDate, int page, int size);

    AdminAlertStatsVO stats();

    AlertQualityStatsVO qualityStats(int days);

    ShadowEvaluationVO shadowEvaluation(int days, String riskIntent, String modelName,
                                        String promptVersion, int page, int size);

    AdminAlertDetailVO detail(Long alertId);

    void assign(Long alertId, Long counselorId, Long operatorId, String reason);

    void close(Long alertId, Long operatorId, String reason);

    void ignore(Long alertId, Long operatorId, String reason);
}