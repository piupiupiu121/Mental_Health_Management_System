import sys, os
sys.stdout.reconfigure(encoding='utf-8', errors='replace')

base = r'D:\Mental_Health_Management_System\mindbridge-server\src\main\java\com\mindbridge'

# === Update TrendService.java ===
fp = base + '/service/TrendService.java'
lines = open(fp, 'rb').read().decode('utf-8').split('\n')

# Add YearMonth import after line 16 (0-based: index 15)
if 'import java.time.YearMonth;' not in lines[15]:
    lines.insert(16, 'import java.time.YearMonth;')

# Mark end of getEmotionTags - it's at index 268 (line 269 after the insert)
# Add new methods. The getEmotionTags closes at index 268.
# After the import insert, our methods should be inserted at the right spot.

# Find getEmotionTags end
end_idx = None
for i, line in enumerate(lines):
    if 'private String getEmotionEmoji' in line:
        end_idx = i  # This is where getEmotionEmoji starts
        break

new_methods = []
new_methods.append('')
new_methods.append('    /**')
new_methods.append('     * GET /api/trends/daily-chats?days=30')
new_methods.append('     * 获取每日AI对话次数，按日期升序返回')
new_methods.append('     */')
new_methods.append('    public List<Map<String, Object>> getDailyChats(Long userId, int days) {')
new_methods.append('        LocalDate sinceDate = LocalDate.now().minusDays(days);')
new_methods.append('        List<ConversationSession> sessions = sessionMapper.selectList(')
new_methods.append('                new LambdaQueryWrapper<ConversationSession>()')
new_methods.append('                        .eq(ConversationSession::getUserId, userId)')
new_methods.append('                        .ge(ConversationSession::getCreateTime, sinceDate.atStartOfDay())')
new_methods.append('                        .orderByAsc(ConversationSession::getCreateTime));')
new_methods.append('        Map<String, Integer> dateCount = new LinkedHashMap<>();')
new_methods.append('        for (ConversationSession s : sessions) {')
new_methods.append('            if (s.getCreateTime() == null) continue;')
new_methods.append('            String d = s.getCreateTime().toLocalDate().format(DATE_FMT);')
new_methods.append('            dateCount.put(d, dateCount.getOrDefault(d, 0) + 1);')
new_methods.append('        }')
new_methods.append('        List<Map<String, Object>> result = new ArrayList<>();')
new_methods.append('        for (Map.Entry<String, Integer> e : dateCount.entrySet()) {')
new_methods.append('            Map<String, Object> item = new LinkedHashMap<>();')
new_methods.append('            item.put("date", e.getKey());')
new_methods.append('            item.put("count", e.getValue());')
new_methods.append('            result.add(item);')
new_methods.append('        }')
new_methods.append('        result.sort((a, b) -> ((String) a.get("date")).compareTo((String) b.get("date")));')
new_methods.append('        return result;')
new_methods.append('    }')
new_methods.append('')
new_methods.append('    /**')
new_methods.append('     * GET /api/trends/monthly-emotion-compare')
new_methods.append('     * 获取本月与上月各情绪类型的打卡次数对比')
new_methods.append('     */')
new_methods.append('    public Map<String, List<Map<String, Object>>> getMonthlyEmotionCompare(Long userId) {')
new_methods.append('        LocalDate now = LocalDate.now();')
new_methods.append('        YearMonth currentYm = YearMonth.from(now);')
new_methods.append('        YearMonth lastYm = currentYm.minusMonths(1);')
new_methods.append('        LocalDate cmStart = currentYm.atDay(1);')
new_methods.append('        LocalDate cmEnd = currentYm.atEndOfMonth();')
new_methods.append('        List<EmotionCheckin> currentCheckins = emotionCheckinMapper.selectList(')
new_methods.append('                new LambdaQueryWrapper<EmotionCheckin>()')
new_methods.append('                        .eq(EmotionCheckin::getUserId, userId)')
new_methods.append('                        .ge(EmotionCheckin::getCheckinDate, cmStart)')
new_methods.append('                        .le(EmotionCheckin::getCheckinDate, cmEnd));')
new_methods.append('        LocalDate lmStart = lastYm.atDay(1);')
new_methods.append('        LocalDate lmEnd = lastYm.atEndOfMonth();')
new_methods.append('        List<EmotionCheckin> lastCheckins = emotionCheckinMapper.selectList(')
new_methods.append('                new LambdaQueryWrapper<EmotionCheckin>()')
new_methods.append('                        .eq(EmotionCheckin::getUserId, userId)')
new_methods.append('                        .ge(EmotionCheckin::getCheckinDate, lmStart)')
new_methods.append('                        .le(EmotionCheckin::getCheckinDate, lmEnd));')
new_methods.append('        Map<String, Integer> cmCount = new LinkedHashMap<>();')
new_methods.append('        for (EmotionCheckin c : currentCheckins) {')
new_methods.append('            if (c.getEmotionType() != null) {')
new_methods.append('                cmCount.put(c.getEmotionType(), cmCount.getOrDefault(c.getEmotionType(), 0) + 1);')
new_methods.append('            }')
new_methods.append('        }')
new_methods.append('        Map<String, Integer> lmCount = new LinkedHashMap<>();')
new_methods.append('        for (EmotionCheckin c : lastCheckins) {')
new_methods.append('            if (c.getEmotionType() != null) {')
new_methods.append('                lmCount.put(c.getEmotionType(), lmCount.getOrDefault(c.getEmotionType(), 0) + 1);')
new_methods.append('            }')
new_methods.append('        }')
new_methods.append('        String[] emotionTypes = {"happy", "sad", "anxious", "calm", "angry", "fear"};')
new_methods.append('        List<Map<String, Object>> currentMonthList = new ArrayList<>();')
new_methods.append('        List<Map<String, Object>> lastMonthList = new ArrayList<>();')
new_methods.append('        for (String type : emotionTypes) {')
new_methods.append('            Map<String, Object> cm = new LinkedHashMap<>();')
new_methods.append('            cm.put("type", type);')
new_methods.append('            cm.put("count", cmCount.getOrDefault(type, 0));')
new_methods.append('            currentMonthList.add(cm);')
new_methods.append('            Map<String, Object> lm = new LinkedHashMap<>();')
new_methods.append('            lm.put("type", type);')
new_methods.append('            lm.put("count", lmCount.getOrDefault(type, 0));')
new_methods.append('            lastMonthList.add(lm);')
new_methods.append('        }')
new_methods.append('        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();')
new_methods.append('        result.put("currentMonth", currentMonthList);')
new_methods.append('        result.put("lastMonth", lastMonthList);')
new_methods.append('        return result;')
new_methods.append('    }')
new_methods.append('')

# Insert new methods before getEmotionEmoji
if end_idx:
    for n in reversed(new_methods):
        lines.insert(end_idx, n)

result = '\n'.join(lines)
open(fp, 'wb').write(result.encode('utf-8'))
print('TrendService.java: updated with YearMonth import + 2 new methods')

# === Update TrendController.java ===
fpc = base + '/controller/TrendController.java'
clines = open(fpc, 'rb').read().decode('utf-8').split('\n')

# Find the closing '}' of the class (last non-empty line before the final close)
# The class ends at line 99 (0-based index 98)
close_idx = None
for i in range(len(clines) - 1, -1, -1):
    if clines[i].strip() == '}':
        close_idx = i
        break

new_endpoints = []
new_endpoints.append('')
new_endpoints.append('    /**')
new_endpoints.append('     * GET /api/trends/daily-mood?days=30')
new_endpoints.append('     * 获取每日平均情绪强度，按日期升序返回')
new_endpoints.append('     */')
new_endpoints.append('    @GetMapping("/daily-mood")')
new_endpoints.append('    public Result<List<Map<String, Object>>> getDailyMood(')
new_endpoints.append('            @RequestParam(defaultValue = "30") int days,')
new_endpoints.append('            HttpServletRequest request) {')
new_endpoints.append('        Long userId = getCurrentUserId(request);')
new_endpoints.append('        if (days < 1 || days > 365) {')
new_endpoints.append('            return Result.error("days 参数范围1-365");')
new_endpoints.append('        }')
new_endpoints.append('        return Result.success(trendService.getEmotionTrend(userId, days));')
new_endpoints.append('    }')
new_endpoints.append('')
new_endpoints.append('    /**')
new_endpoints.append('     * GET /api/trends/daily-chats?days=30')
new_endpoints.append('     * 获取每日AI对话次数，按日期升序返回')
new_endpoints.append('     */')
new_endpoints.append('    @GetMapping("/daily-chats")')
new_endpoints.append('    public Result<List<Map<String, Object>>> getDailyChats(')
new_endpoints.append('            @RequestParam(defaultValue = "30") int days,')
new_endpoints.append('            HttpServletRequest request) {')
new_endpoints.append('        Long userId = getCurrentUserId(request);')
new_endpoints.append('        if (days < 1 || days > 365) {')
new_endpoints.append('            return Result.error("days 参数范围1-365");')
new_endpoints.append('        }')
new_endpoints.append('        return Result.success(trendService.getDailyChats(userId, days));')
new_endpoints.append('    }')
new_endpoints.append('')
new_endpoints.append('    /**')
new_endpoints.append('     * GET /api/trends/monthly-emotion-compare')
new_endpoints.append('     * 获取本月与上月各情绪类型的打卡次数对比')
new_endpoints.append('     */')
new_endpoints.append('    @GetMapping("/monthly-emotion-compare")')
new_endpoints.append('    public Result<Map<String, List<Map<String, Object>>>> getMonthlyEmotionCompare(')
new_endpoints.append('            HttpServletRequest request) {')
new_endpoints.append('        Long userId = getCurrentUserId(request);')
new_endpoints.append('        return Result.success(trendService.getMonthlyEmotionCompare(userId));')
new_endpoints.append('    }')
new_endpoints.append('')

# Insert before class closing brace
if close_idx:
    for n in reversed(new_endpoints):
        clines.insert(close_idx, n)

result2 = '\n'.join(clines)
open(fpc, 'wb').write(result2.encode('utf-8'))
print('TrendController.java: updated with 3 new endpoints')

# === Update trends.ts ===
fts = r'D:\Mental_Health_Management_System\mindbridge-web\src\api\trends.ts'
tslines = open(fts, 'rb').read().decode('utf-8').split('\n')

# Append new API functions at end
new_apis = []
new_apis.append('')
new_apis.append('/** 获取每日平均情绪强度 */')
new_apis.append('export function fetchDailyMood(days: number): Promise<ApiResponse<Array<{ date: string; avgIntensity: number }>>> {')
new_apis.append('  return request.get("/api/trends/daily-mood", { params: { days } }).then((res) => res.data);')
new_apis.append('}')
new_apis.append('')
new_apis.append('/** 获取每日AI对话次数 */')
new_apis.append('export function fetchDailyChats(days: number): Promise<ApiResponse<Array<{ date: string; count: number }>>> {')
new_apis.append('  return request.get("/api/trends/daily-chats", { params: { days } }).then((res) => res.data);')
new_apis.append('}')
new_apis.append('')
new_apis.append('/**')
new_apis.append(' * 获取月度情绪对比')
new_apis.append(' * 返回：{ currentMonth: [{type, count}], lastMonth: [{type, count}] }')
new_apis.append(' */')
new_apis.append('export function fetchMonthlyEmotionCompare(): Promise<ApiResponse<{')
new_apis.append('  currentMonth: Array<{ type: string; count: number }>;')
new_apis.append('  lastMonth: Array<{ type: string; count: number }>;')
new_apis.append('}>> {')
new_apis.append('  return request.get("/api/trends/monthly-emotion-compare").then((res) => res.data);')
new_apis.append('}')

tslines.extend(new_apis)
result3 = '\n'.join(tslines)
open(fts, 'wb').write(result3.encode('utf-8'))
print('trends.ts: updated with 3 new API functions')

print()
print('All backend files updated successfully!')
