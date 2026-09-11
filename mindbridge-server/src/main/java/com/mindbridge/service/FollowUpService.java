package com.mindbridge.service;

import com.mindbridge.dto.CloseCaseRequest;
import com.mindbridge.dto.EscalateRequest;
import com.mindbridge.dto.FollowUpRequest;
import com.mindbridge.dto.ReturnVisitRequest;
import com.mindbridge.vo.FollowUpCaseVO;
import com.mindbridge.vo.FollowUpRecordVO;

import java.util.List;

/**
 * 人工跟进服务（我的跟进案例、跟进记录、回访提醒、转介升级、结案）
 */
public interface FollowUpService {

    /**
     * 我的跟进案例列表（已接警且处理中 / 已结案），含最近跟进与回访状态
     */
    List<FollowUpCaseVO> listMyCases(Long counselorId, String role);

    /**
     * 某案例的跟进记录时间线（倒序）
     */
    List<FollowUpRecordVO> listRecords(Long alertId, Long counselorId, String role);

    /**
     * 填写跟进记录（可选安排下次回访时间）
     */
    FollowUpRecordVO addFollowUp(Long alertId, Long counselorId, String role, FollowUpRequest request);

    /**
     * 完成回访（记录本次回访执行情况）
     */
    FollowUpRecordVO completeReturnVisit(Long alertId, Long counselorId, String role, ReturnVisitRequest request);

    /**
     * 转介升级（专业医院 / 危机热线），并向来访者推送系统消息
     */
    FollowUpRecordVO escalate(Long alertId, Long counselorId, String role, EscalateRequest request);

    /**
     * 结案（写结案记录并关闭预警）
     */
    FollowUpRecordVO closeCase(Long alertId, Long counselorId, String role, CloseCaseRequest request);
}
