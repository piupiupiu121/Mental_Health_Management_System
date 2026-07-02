package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mindbridge.entity.EmotionCheckin;
import com.mindbridge.mapper.EmotionCheckinMapper;
import com.mindbridge.service.EmotionCheckinService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 情绪打卡服务实现
 */
@Slf4j
@Service
public class EmotionCheckinServiceImpl extends ServiceImpl<EmotionCheckinMapper, EmotionCheckin>
        implements EmotionCheckinService {

    @Override
    public EmotionCheckin addCheckin(EmotionCheckin checkin, Long userId) {
        checkin.setUserId(userId);
        checkin.setCheckinDate(LocalDate.now());
        // 查询当天是否已有打卡记录：存在则更新，不存在则新增
        EmotionCheckin existing = getTodayCheckin(userId);
        if (existing != null) {
            existing.setEmotionType(checkin.getEmotionType());
            existing.setIntensity(checkin.getIntensity());
            existing.setTags(checkin.getTags());
            existing.setDiaryText(checkin.getDiaryText());
            existing.setDiaryImage(checkin.getDiaryImage());
            this.updateById(existing);
            log.info("情绪打卡更新成功: userId={}, emotionType={}, intensity={}", userId, checkin.getEmotionType(), checkin.getIntensity());
            return existing;
        } else {
            this.save(checkin);
            log.info("情绪打卡成功: userId={}, emotionType={}, intensity={}", userId, checkin.getEmotionType(), checkin.getIntensity());
            return checkin;
        }
    }

    @Override
    public EmotionCheckin getTodayCheckin(Long userId) {
        LambdaQueryWrapper<EmotionCheckin> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EmotionCheckin::getUserId, userId)
                .eq(EmotionCheckin::getCheckinDate, LocalDate.now());
        return this.getOne(wrapper);
    }

    @Override
    public List<Map<String, Object>> getTrend(Long userId, int days) {
        LambdaQueryWrapper<EmotionCheckin> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EmotionCheckin::getUserId, userId)
                .ge(EmotionCheckin::getCheckinDate, LocalDate.now().minusDays(days))
                .orderByAsc(EmotionCheckin::getCheckinDate);

        List<EmotionCheckin> list = this.list(wrapper);

        return list.stream().map(e -> {
            Map<String, Object> map = new HashMap<>();
            map.put("date", e.getCheckinDate().toString());
            map.put("intensity", e.getIntensity());
            return map;
        }).collect(Collectors.toList());
    }

    @Override
    public List<Map<String, Object>> getTags(Long userId, int days) {
        LambdaQueryWrapper<EmotionCheckin> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EmotionCheckin::getUserId, userId)
                .isNotNull(EmotionCheckin::getTags)
                .ne(EmotionCheckin::getTags, "")
                .ge(EmotionCheckin::getCheckinDate, LocalDate.now().minusDays(days));

        List<EmotionCheckin> list = this.list(wrapper);

        // 解析 tags（逗号分隔），统计词频
        Map<String, Integer> tagCount = new LinkedHashMap<>();
        for (EmotionCheckin checkin : list) {
            String[] tags = checkin.getTags().split(",");
            for (String tag : tags) {
                String trimmed = tag.trim();
                if (!trimmed.isEmpty()) {
                    tagCount.merge(trimmed, 1, Integer::sum);
                }
            }
        }

        // 按次数降序排列，取前10
        return tagCount.entrySet().stream()
                .map(e -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("name", e.getKey());
                    map.put("value", e.getValue());
                    return map;
                })
                .sorted((a, b) -> Integer.compare((int) b.get("value"), (int) a.get("value")))
                .limit(10)
                .collect(Collectors.toList());
    }
}
