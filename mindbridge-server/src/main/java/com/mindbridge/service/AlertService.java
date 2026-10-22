package com.mindbridge.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.mindbridge.dto.AlertQualityFeedbackRequest;
import com.mindbridge.dto.CounselorTransferRequest;
import com.mindbridge.entity.AlertRecord;
import com.mindbridge.vo.AlertSessionVO;
import com.mindbridge.vo.AlertStatsVO;
import com.mindbridge.vo.AlertVO;
import com.mindbridge.vo.CounselorTransferTargetVO;

import java.util.List;

/**
 * 预警记录服务接口
 */
public interface AlertService extends IService<AlertRecord> {

    /**
     * 查询预警列表（脱敏），按风险等级 + 创建时间排序
     * @param counselorId 当前疏导师ID；非空时仅返回本人预警和公共池预警
     * @param status    状态筛选（可为空）
     * @param riskLevel 风险等级筛选（可为空）
     * @param keyword   关键词筛选：来访者编号 / 触发内容（可为空）
     */
    List<AlertVO> listAlerts(Long counselorId, String status, String riskLevel, String keyword);

    /**
     * 查询预警工作台统计卡片
     */
    AlertStatsVO getStats(Long counselorId);

    /**
     * 智能分发预警：匹配专长疏导师并定向推送，否则进入公共预警池。
     */
    void dispatchAlert(AlertRecord alert);

    /**
     * 释放超时未接警或疏导师不可用的预分配，并重新广播到公共预警池。
     */
    void releaseToPublicPool(Long alertId, Long expectedCounselorId, String reason);

    /** 当前疏导师可转介的目标疏导师列表。 */
    List<CounselorTransferTargetVO> listTransferTargets(Long counselorId);

    /** 当前疏导师将处理中案例转介给其他疏导师。 */
    void transferAlert(Long alertId, Long counselorId, CounselorTransferRequest request);

    /**
     * 接警：将待处理预警认领到当前疏导师名下，状态变为 processing
     * @param alertId     预警ID
     * @param counselorId 当前疏导师用户ID
     */
    AlertVO claimAlert(Long alertId, Long counselorId);

    /**
     * 查询脱敏会话详情（预警信息 + 关联会话消息时间线，内容已脱敏）
     *
     * @param alertId      预警ID
     * @param requesterId  当前登录用户ID
     * @param requesterRole 当前登录用户角色
     */
    AlertSessionVO getSessionDetail(Long alertId, Long requesterId, String requesterRole);

    /**
     * 疏导师提交预警质量反馈。
     */
    void submitQualityFeedback(Long alertId, Long counselorId, AlertQualityFeedbackRequest request);
}
