package com.mindbridge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mindbridge.entity.ConversationSession;
import com.mindbridge.entity.EmotionCheckin;
import com.mindbridge.entity.PsychologicalAssessment;
import com.mindbridge.mapper.ConversationSessionMapper;
import com.mindbridge.mapper.EmotionCheckinMapper;
import com.mindbridge.mapper.PsychologicalAssessmentMapper;
import com.mindbridge.service.EmotionCheckinService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TrendService {

    @Autowired
    private EmotionCheckinMapper emotionCheckinMapper;

    @Autowired
    private PsychologicalAssessmentMapper assessmentMapper;

    @Autowired
    private ConversationSessionMapper sessionMapper;

    @Autowired
    private EmotionCheckinService emotionCheckinService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * GET /api/trends/daily-mood?days=30
     * 获取每日平均情绪强度，按日期升序，缺省日期补0
     */
    public List<Map<String, Object>> getDailyMood(Long userId, int days) {
        LocalDate sinceDate = LocalDate.now().minusDays(days);
        List<EmotionCheckin> checkins = emotionCheckinMapper.selectList(
                new LambdaQueryWrapper<EmotionCheckin>()
                        .eq(EmotionCheckin::getUserId, userId)
                        .ge(EmotionCheckin::getCheckinDate, sinceDate)
                        .le(EmotionCheckin::getCheckinDate, LocalDate.now())
                        .orderByAsc(EmotionCheckin::getCheckinDate));

        Map<String, List<Integer>> dateIntensities = new LinkedHashMap<>();
        for (EmotionCheckin c : checkins) {
            if (c.getCheckinDate() != null && c.getIntensity() != null) {
                String d = c.getCheckinDate().format(DATE_FMT);
                dateIntensities.computeIfAbsent(d, k -> new ArrayList<>()).add(c.getIntensity());
            }
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate date = sinceDate.plusDays(i);
            String dateStr = date.format(DATE_FMT);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", dateStr);
            List<Integer> intensities = dateIntensities.get(dateStr);
            if (intensities != null && !intensities.isEmpty()) {
                double avg = intensities.stream().mapToInt(Integer::intValue).average().orElse(0.0);
                item.put("avgIntensity", Math.round(avg * 10.0) / 10.0);
            } else {
                item.put("avgIntensity", 0);
            }
            result.add(item);
        }
        return result;
    }

    /**
     * 获取用户统一般时间轴数据（按时间排序）     */
    public List<Map<String, Object>> getTimeline(Long userId, int days, String type) {
        LocalDate sinceDate = LocalDate.now().minusDays(days);
        List<Map<String, Object>> allItems = new ArrayList<>();

        // 1. 查询
        if ("all".equals(type) || "emotion".equals(type)) {
            List<EmotionCheckin> checkins = emotionCheckinMapper.selectList(
                    new LambdaQueryWrapper<EmotionCheckin>()
                            .eq(EmotionCheckin::getUserId, userId)
                            .ge(EmotionCheckin::getCheckinDate, sinceDate)
                            .orderByDesc(EmotionCheckin::getCreateTime)
            );
            for (EmotionCheckin c : checkins) {
                List<String> tags = c.getTags() != null && !c.getTags().isEmpty()
                        ? Arrays.stream(c.getTags().split(","))
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .collect(Collectors.toList())
                        : new ArrayList<>();

                String label = getEmotionLabel(c.getEmotionType());
                String emoji = getEmotionEmoji(c.getEmotionType());
                String summary = c.getDiaryText() != null && !c.getDiaryText().isEmpty()
                        ? (c.getDiaryText().length() > 50 ? c.getDiaryText().substring(0, 50) + "..." : c.getDiaryText())
                        : "强度 " + c.getIntensity() + "/5";

                Map<String, Object> detail = new LinkedHashMap<>();
                detail.put("id", c.getId());
                detail.put("emotionType", c.getEmotionType());
                detail.put("intensity", c.getIntensity());
                detail.put("diaryText", c.getDiaryText());
                detail.put("diaryImage", c.getDiaryImage());

                Map<String, Object> item = new LinkedHashMap<>();
                item.put("type", "emotion_checkin");
                item.put("date", c.getCheckinDate() != null ? c.getCheckinDate().format(DATE_FMT) : "");
                item.put("time", c.getCreateTime() != null ? c.getCreateTime().format(TIME_FMT) : "");
                item.put("title", emoji + " " + label);
                item.put("summary", summary);
                item.put("tags", tags);
                item.put("detail", detail);
                allItems.add(item);
            }
        }

        // 2. 查询
        if ("all".equals(type) || "assessment".equals(type)) {
            List<PsychologicalAssessment> assessments = assessmentMapper.selectList(
                    new LambdaQueryWrapper<PsychologicalAssessment>()
                            .eq(PsychologicalAssessment::getUserId, userId)
                            .ge(PsychologicalAssessment::getCreateTime, sinceDate.atStartOfDay())
                            .orderByDesc(PsychologicalAssessment::getCreateTime)
            );
            for (PsychologicalAssessment a : assessments) {
                String risk = getRiskLabel(a.getRiskLevel());

                List<String> tagList = new ArrayList<>();
                tagList.add(a.getScaleType());
                if (a.getRiskLevel() != null && !"normal".equals(a.getRiskLevel())) {
                    tagList.add(risk);
                }

                Map<String, Object> detail = new LinkedHashMap<>();
                detail.put("id", a.getId());
                detail.put("scaleType", a.getScaleType());
                detail.put("totalScore", a.getTotalScore());
                detail.put("riskLevel", a.getRiskLevel());
                detail.put("interpretation", a.getInterpretation());

                Map<String, Object> item = new LinkedHashMap<>();
                item.put("type", "assessment");
                item.put("date", a.getCreateTime() != null ? a.getCreateTime().format(DATE_FMT) : "");
                item.put("time", a.getCreateTime() != null ? a.getCreateTime().format(TIME_FMT) : "");
                item.put("title", a.getScaleType() + " 测评结果");
                item.put("summary", "总分 " + a.getTotalScore() + " 鍒?路 " + risk);
                item.put("tags", tagList);
                item.put("detail", detail);
                allItems.add(item);
            }
        }

        // 3. 查询据
        if ("all".equals(type) || "chat".equals(type)) {
            List<ConversationSession> sessions = sessionMapper.selectList(
                    new LambdaQueryWrapper<ConversationSession>()
                            .eq(ConversationSession::getUserId, userId)
                            .ge(ConversationSession::getStartTime, sinceDate.atStartOfDay())
                            .orderByDesc(ConversationSession::getCreateTime)
            );
            for (ConversationSession s : sessions) {
                String title = (s.getSessionTitle() != null && !s.getSessionTitle().isEmpty())
                        ? s.getSessionTitle() : "AI 对话数据";
                String summary = (s.getMessageCount() != null ? s.getMessageCount() : 0) + " 条息";

                List<String> tagList = new ArrayList<>();
                tagList.add("曰");
                if (s.getStatus() != null && "closed".equals(s.getStatus())) {
                    tagList.add("呀束");
                }

                Map<String, Object> detail = new LinkedHashMap<>();
                detail.put("id", s.getId());
                detail.put("sessionTitle", s.getSessionTitle());
                detail.put("messageCount", s.getMessageCount());
                detail.put("satisfaction", s.getSatisfaction());
                detail.put("status", s.getStatus());

                LocalDateTime refTime = s.getCreateTime() != null ? s.getCreateTime() : s.getStartTime();
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("type", "chat_session");
                item.put("date", refTime != null ? refTime.format(DATE_FMT) : "");
                item.put("time", refTime != null ? refTime.format(TIME_FMT) : "");
                item.put("title", title);
                item.put("summary", summary);
                item.put("tags", tagList);
                item.put("detail", detail);
                allItems.add(item);
            }
        }

        // 4. 时䵹序排序（缺日期，俦时）
        allItems.sort((a, b) -> {
            int c = ((String) b.get("date")).compareTo((String) a.get("date"));
            if (c != 0) return c;
            return ((String) b.get("time")).compareTo((String) a.get("time"));
        });

        return allItems;
    }

    /**
     * 获取统计数据
     */
    public Map<String, Object> getStats(Long userId, int days, String type) {
        LocalDate sinceDate = LocalDate.now().minusDays(days);

        long checkinCount = emotionCheckinMapper.selectCount(
                new LambdaQueryWrapper<EmotionCheckin>()
                        .eq(EmotionCheckin::getUserId, userId)
                        .ge(EmotionCheckin::getCheckinDate, sinceDate));

        long assessmentCount = assessmentMapper.selectCount(
                new LambdaQueryWrapper<PsychologicalAssessment>()
                        .eq(PsychologicalAssessment::getUserId, userId)
                        .ge(PsychologicalAssessment::getCreateTime, sinceDate.atStartOfDay()));

        long sessionCount = sessionMapper.selectCount(
                new LambdaQueryWrapper<ConversationSession>()
                        .eq(ConversationSession::getUserId, userId)
                        .ge(ConversationSession::getStartTime, sinceDate.atStartOfDay())
                        .ne(ConversationSession::getStatus, "hidden"));

        // 计算平均情绪强度
        List<EmotionCheckin> checkins = emotionCheckinMapper.selectList(
                new LambdaQueryWrapper<EmotionCheckin>()
                        .eq(EmotionCheckin::getUserId, userId)
                        .ge(EmotionCheckin::getCheckinDate, sinceDate)
                        .isNotNull(EmotionCheckin::getIntensity));
        double avgIntensity = checkins.stream()
                .filter(c -> c.getIntensity() != null)
                .mapToInt(EmotionCheckin::getIntensity)
                .average()
                .orElse(0.0);

        Map<String, Object> stats = new LinkedHashMap<>();
        if (!"all".equals(type)) {
            if ("emotion".equals(type)) {
                assessmentCount = 0L;
                sessionCount = 0L;
            } else if ("assessment".equals(type)) {
                checkinCount = 0L;
                sessionCount = 0L;
            } else if ("chat".equals(type)) {
                checkinCount = 0L;
                assessmentCount = 0L;
            }
        }
        stats.put("checkinCount", checkinCount);
        stats.put("assessmentCount", assessmentCount);
        stats.put("sessionCount", sessionCount);
        stats.put("avgIntensity", Math.round(avgIntensity * 10.0) / 10.0);
        return stats;
    }

    /**
     * 黪（繎 days 澶╋紝按棩期仛合钩均己搴︼紝升簭排垪锛?     */
    public List<Map<String, Object>> getEmotionTrend(Long userId, int days) {
        LocalDate sinceDate = LocalDate.now().minusDays(days);
        List<EmotionCheckin> checkins = emotionCheckinMapper.selectList(
                new LambdaQueryWrapper<EmotionCheckin>()
                        .eq(EmotionCheckin::getUserId, userId)
                        .ge(EmotionCheckin::getCheckinDate, sinceDate)
                        .orderByAsc(EmotionCheckin::getCheckinDate));
        // 按棩期分组，计算平均强度
        Map<String, List<Integer>> dateMap = new LinkedHashMap<>();
        for (EmotionCheckin c : checkins) {
            if (c.getIntensity() == null) continue;
            String d = c.getCheckinDate().format(DATE_FMT);
            dateMap.computeIfAbsent(d, k -> new ArrayList<>()).add(c.getIntensity());
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, List<Integer>> e : dateMap.entrySet()) {
            double avg = e.getValue().stream().mapToInt(i -> i).average().orElse(0.0);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", e.getKey());
            item.put("intensity", Math.round(avg * 10.0) / 10.0);
            result.add(item);
        }
        result.sort((a, b) -> ((String) a.get("date")).compareTo((String) b.get("date")));
        return result;
    }

    /**
     * 获取标签统计（分析各种标签，统计频率，取前10）     */
    public List<Map<String, Object>> getEmotionTags(Long userId, int days) {
        LocalDate sinceDate = LocalDate.now().minusDays(days);
        List<EmotionCheckin> checkins = emotionCheckinMapper.selectList(
                new LambdaQueryWrapper<EmotionCheckin>()
                        .eq(EmotionCheckin::getUserId, userId)
                        .ge(EmotionCheckin::getCheckinDate, sinceDate));
        Map<String, Integer> tagCount = new LinkedHashMap<>();
        for (EmotionCheckin c : checkins) {
            if (c.getTags() == null || c.getTags().isEmpty()) continue;
            for (String tag : c.getTags().split(",")) {
                String t = tag.trim();
                if (!t.isEmpty()) {
                    tagCount.put(t, tagCount.getOrDefault(t, 0) + 1);
                }
            }
        }
        return tagCount.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(10)
                .map(e -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("name", e.getKey());
                    item.put("value", e.getValue());
                    return item;
                })
                .collect(Collectors.toList());
    }


    /**
     * GET /api/trends/daily-chats?days=30
     * 获取每日AI对话次数，按日期升序返回
     */
    public List<Map<String, Object>> getDailyChats(Long userId, int days) {
        LocalDate sinceDate = LocalDate.now().minusDays(days);
        List<ConversationSession> sessions = sessionMapper.selectList(
                new LambdaQueryWrapper<ConversationSession>()
                        .eq(ConversationSession::getUserId, userId)
                        .ge(ConversationSession::getStartTime, sinceDate.atStartOfDay())
                        .ne(ConversationSession::getStatus, "hidden")
                        .orderByAsc(ConversationSession::getCreateTime));
        Map<String, Integer> dateCount = new LinkedHashMap<>();
        for (ConversationSession s : sessions) {
            if (s.getCreateTime() == null) continue;
            String d = s.getCreateTime().toLocalDate().format(DATE_FMT);
            dateCount.put(d, dateCount.getOrDefault(d, 0) + 1);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, Integer> e : dateCount.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", e.getKey());
            item.put("count", e.getValue());
            result.add(item);
        }
        result.sort((a, b) -> ((String) a.get("date")).compareTo((String) b.get("date")));
        return result;
    }

    /**
     * GET /api/trends/monthly-emotion-compare
     * 获取本月与上月各情绪类型的打卡次数对比
     */
    public Map<String, List<Map<String, Object>>> getMonthlyEmotionCompare(Long userId) {
        LocalDate now = LocalDate.now();
        YearMonth currentYm = YearMonth.from(now);
        YearMonth lastYm = currentYm.minusMonths(1);
        LocalDate cmStart = currentYm.atDay(1);
        LocalDate cmEnd = currentYm.atEndOfMonth();
        List<EmotionCheckin> currentCheckins = emotionCheckinMapper.selectList(
                new LambdaQueryWrapper<EmotionCheckin>()
                        .eq(EmotionCheckin::getUserId, userId)
                        .ge(EmotionCheckin::getCheckinDate, cmStart)
                        .le(EmotionCheckin::getCheckinDate, cmEnd));
        LocalDate lmStart = lastYm.atDay(1);
        LocalDate lmEnd = lastYm.atEndOfMonth();
        List<EmotionCheckin> lastCheckins = emotionCheckinMapper.selectList(
                new LambdaQueryWrapper<EmotionCheckin>()
                        .eq(EmotionCheckin::getUserId, userId)
                        .ge(EmotionCheckin::getCheckinDate, lmStart)
                        .le(EmotionCheckin::getCheckinDate, lmEnd));
        Map<String, Integer> cmCount = new LinkedHashMap<>();
        for (EmotionCheckin c : currentCheckins) {
            if (c.getEmotionType() != null) {
                cmCount.put(c.getEmotionType(), cmCount.getOrDefault(c.getEmotionType(), 0) + 1);
            }
        }
        Map<String, Integer> lmCount = new LinkedHashMap<>();
        for (EmotionCheckin c : lastCheckins) {
            if (c.getEmotionType() != null) {
                lmCount.put(c.getEmotionType(), lmCount.getOrDefault(c.getEmotionType(), 0) + 1);
            }
        }
        String[] emotionTypes = {"happy", "calm", "sad", "anxious", "angry", "tired"};
        List<Map<String, Object>> currentMonthList = new ArrayList<>();
        List<Map<String, Object>> lastMonthList = new ArrayList<>();
        for (String type : emotionTypes) {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("type", type);
            cm.put("count", cmCount.getOrDefault(type, 0));
            currentMonthList.add(cm);
            Map<String, Object> lm = new LinkedHashMap<>();
            lm.put("type", type);
            lm.put("count", lmCount.getOrDefault(type, 0));
            lastMonthList.add(lm);
        }
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
        result.put("currentMonth", currentMonthList);
        result.put("lastMonth", lastMonthList);
        return result;
    }

    private String getEmotionEmoji(String type) {
        if (type == null) return ":grey_question:";
        Map<String, String> m = new LinkedHashMap<>();
        m.put("happy", ":smile:");
        m.put("sad", ":cry:");
        m.put("anxious", ":anxious:");
        m.put("calm", ":calm:");
        m.put("angry", ":angry:");
        m.put("fear", ":fear:");
        m.put("surprise", ":surprise:");
        m.put("neutral", ":neutral:");
        return m.getOrDefault(type, type);
    }

    private String getEmotionLabel(String type) {
        if (type == null) return "未知";
        Map<String, String> m = new LinkedHashMap<>();
        m.put("happy", "开心");
        m.put("sad", "悲伤");
        m.put("anxious", "焦虑");
        m.put("calm", "平静");
        m.put("angry", "愤怒");
        m.put("fear", "恐惧");
        m.put("tired", "疲惫");
        m.put("surprise", "惊讶");
        m.put("neutral", "一般");
        return m.getOrDefault(type, type);
    }

    private String getRiskLabel(String level) {
        if (level == null) return "未知";
        Map<String, String> m = new LinkedHashMap<>();
        m.put("normal", "正常");
        m.put("mild", "轻度");
        m.put("moderate", "中度");
        m.put("severe", "重度");
        return m.getOrDefault(level, level);
    }
}
