package com.mindbridge.service;

import com.mindbridge.vo.AdminDashboardVO;

/** 管理端仪表盘服务。 */
public interface AdminDashboardService {
    AdminDashboardVO getOverview(int days);
}