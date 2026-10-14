package com.mindbridge.service;

import com.mindbridge.vo.WorkStatisticsVO;

/** 个人工作统计服务。 */
public interface WorkStatisticsService {

    /**
     * 查询当前用户的工作统计。
     *
     * @param userId 当前用户ID；疏导师统计本人，管理员统计全量
     * @param role   当前用户角色
     * @param days   趋势统计天数（7-365）
     */
    WorkStatisticsVO getStatistics(Long userId, String role, int days);
}