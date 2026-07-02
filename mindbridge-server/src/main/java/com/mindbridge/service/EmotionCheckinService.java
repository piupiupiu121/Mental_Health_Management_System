package com.mindbridge.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.mindbridge.entity.EmotionCheckin;

import java.util.List;
import java.util.Map;

/**
 * 情绪打卡服务接口
 */
public interface EmotionCheckinService extends IService<EmotionCheckin> {

    /**
     * 新增情绪打卡记录
     * @param checkin 打卡信息（不含 userId 和 checkinDate）
     * @param userId  当前登录用户ID
     * @return 保存后的完整对象
     */
    EmotionCheckin addCheckin(EmotionCheckin checkin, Long userId);

    /**
     * 查询当前用户今天的打卡记录
     * @param userId 用户ID
     * @return 今天的打卡记录，没有则返回 null
     */
    EmotionCheckin getTodayCheckin(Long userId);

    /**
     * 获取近 days 天情绪趋势
     * @param userId 用户ID
     * @param days   天数
     * @return 包含 date 和 intensity 的列表
     */
    List<Map<String, Object>> getTrend(Long userId, int days);

    /**
     * 获取近 days 天情绪标签统计
     * @param userId 用户ID
     * @param days   天数
     * @return 包含 name 和 value 的列表（词频降序，取前10）
     */
    List<Map<String, Object>> getTags(Long userId, int days);
}
