package com.mindbridge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mindbridge.dto.AppointmentCreateRequest;
import com.mindbridge.dto.CounselorProfileRequest;
import com.mindbridge.dto.CounselorScheduleRequest;
import com.mindbridge.entity.AppointmentNotification;
import com.mindbridge.entity.CounselorAppointment;
import com.mindbridge.entity.CounselorProfile;
import com.mindbridge.entity.CounselorSchedule;
import com.mindbridge.entity.User;
import com.mindbridge.exception.ForbiddenException;
import com.mindbridge.mapper.AppointmentNotificationMapper;
import com.mindbridge.mapper.CounselorAppointmentMapper;
import com.mindbridge.mapper.CounselorProfileMapper;
import com.mindbridge.mapper.CounselorScheduleMapper;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.AppointmentCommunicationService;
import com.mindbridge.service.CounselorAppointmentService;
import com.mindbridge.vo.AppointmentNotificationVO;
import com.mindbridge.vo.AppointmentVO;
import com.mindbridge.vo.AvailableSlotVO;
import com.mindbridge.vo.CounselorProfileVO;
import com.mindbridge.vo.CounselorScheduleVO;
import com.mindbridge.vo.CounselorSummaryVO;
import com.mindbridge.util.IssueTypeCatalog;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 心理疏导师预约服务实现。 */
@Service
public class CounselorAppointmentServiceImpl implements CounselorAppointmentService {

    private static final Set<String> ACTIVE_STATUSES = Set.of("pending", "confirmed");
    private static final Set<String> CONSULTATION_TYPES = Set.of("text", "voice", "video");
    private static final LocalTime WORK_START = LocalTime.of(8, 0);
    private static final LocalTime WORK_END = LocalTime.of(21, 0);
    private static final int SLOT_MINUTES = 50;
    private static final int SLOT_STEP_MINUTES = 60;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired
    private CounselorAppointmentMapper appointmentMapper;

    @Autowired
    private CounselorProfileMapper profileMapper;

    @Autowired
    private CounselorScheduleMapper scheduleMapper;

    @Autowired
    private AppointmentNotificationMapper notificationMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private AppointmentCommunicationService appointmentCommunicationService;

    @Override
    public List<CounselorSummaryVO> listCounselors() {
        List<User> counselors = userMapper.selectList(new LambdaQueryWrapper<User>()
                .eq(User::getRole, "counselor")
                .eq(User::getStatus, 1)
                .orderByAsc(User::getNickname)
                .orderByAsc(User::getUserId));
        if (counselors.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> counselorIds = counselors.stream().map(User::getUserId).collect(Collectors.toSet());
        Map<Long, CounselorProfile> profiles = profileMapper.selectList(new LambdaQueryWrapper<CounselorProfile>()
                        .in(CounselorProfile::getCounselorId, counselorIds))
                .stream().collect(Collectors.toMap(CounselorProfile::getCounselorId, Function.identity()));
        Set<Long> configuredIds = scheduleMapper.selectList(new LambdaQueryWrapper<CounselorSchedule>()
                        .in(CounselorSchedule::getCounselorId, counselorIds)
                        .eq(CounselorSchedule::getEnabled, 1))
                .stream().map(CounselorSchedule::getCounselorId).collect(Collectors.toSet());
        return counselors.stream()
                .map(item -> toCounselorSummary(item, profiles.get(item.getUserId()),
                        configuredIds.contains(item.getUserId())))
                .collect(Collectors.toList());
    }

    @Override
    public List<AvailableSlotVO> listAvailableSlots(Long counselorId, LocalDate date) {
        User counselor = userMapper.selectById(counselorId);
        requireAvailableCounselor(counselor);
        if (date == null) {
            throw new IllegalArgumentException("请选择预约日期");
        }
        LocalDate today = LocalDate.now();
        if (date.isBefore(today)) {
            return Collections.emptyList();
        }
        if (date.isAfter(today.plusDays(90))) {
            throw new IllegalArgumentException("暂只支持查看未来90天内的排班");
        }
        List<CounselorSchedule> schedules = scheduleMapper.selectList(new LambdaQueryWrapper<CounselorSchedule>()
                .eq(CounselorSchedule::getCounselorId, counselorId)
                .eq(CounselorSchedule::getWeekday, date.getDayOfWeek().getValue())
                .eq(CounselorSchedule::getEnabled, 1)
                .orderByAsc(CounselorSchedule::getStartTime));
        if (schedules.isEmpty()) {
            return Collections.emptyList();
        }
        Set<LocalTime> occupiedStarts = appointmentMapper.selectList(new LambdaQueryWrapper<CounselorAppointment>()
                        .eq(CounselorAppointment::getCounselorId, counselorId)
                        .eq(CounselorAppointment::getAppointmentDate, date)
                        .in(CounselorAppointment::getStatus, ACTIVE_STATUSES))
                .stream().map(CounselorAppointment::getStartTime).collect(Collectors.toSet());

        LocalTime earliest = date.equals(today) ? LocalTime.now().plusMinutes(15).withSecond(0).withNano(0) : null;
        Set<LocalTime> generated = new HashSet<>();
        List<AvailableSlotVO> slots = new ArrayList<>();
        for (CounselorSchedule schedule : schedules) {
            LocalTime start = normalizeTime(schedule.getStartTime());
            LocalTime end = normalizeTime(schedule.getEndTime());
            while (!start.plusMinutes(SLOT_MINUTES).isAfter(end)) {
                LocalTime slotEnd = start.plusMinutes(SLOT_MINUTES);
                boolean available = !occupiedStarts.contains(start)
                        && (earliest == null || !start.isBefore(earliest))
                        && generated.add(start);
                if (available) {
                    AvailableSlotVO slot = new AvailableSlotVO();
                    slot.setStartTime(start);
                    slot.setEndTime(slotEnd);
                    slot.setLabel(start.format(TIME_FORMATTER) + " - " + slotEnd.format(TIME_FORMATTER));
                    slots.add(slot);
                }
                start = start.plusMinutes(SLOT_STEP_MINUTES);
            }
        }
        slots.sort(Comparator.comparing(AvailableSlotVO::getStartTime));
        return slots;
    }

    @Override
    public List<AppointmentVO> listUserAppointments(Long userId) {
        List<CounselorAppointment> records = appointmentMapper.selectList(
                new LambdaQueryWrapper<CounselorAppointment>()
                        .eq(CounselorAppointment::getUserId, userId)
                        .orderByDesc(CounselorAppointment::getAppointmentDate)
                        .orderByDesc(CounselorAppointment::getStartTime));
        return enrich(records);
    }

    @Override
    @Transactional
    public AppointmentVO create(Long userId, AppointmentCreateRequest request) {
        // 锁定疏导师账号，避免并发请求同时通过时间段校验。
        User counselor = userMapper.selectByIdForUpdate(request.getCounselorId());
        requireAvailableCounselor(counselor);

        LocalDate today = LocalDate.now();
        LocalDate appointmentDate = request.getAppointmentDate();
        LocalTime startTime = normalizeTime(request.getStartTime());
        LocalTime endTime = normalizeTime(request.getEndTime());
        String consultationType = normalize(request.getConsultationType());

        if (appointmentDate == null || appointmentDate.isBefore(today)) {
            throw new IllegalArgumentException("预约日期不能早于今天");
        }
        if (appointmentDate.isAfter(today.plusDays(90))) {
            throw new IllegalArgumentException("暂只支持预约未来90天内的服务");
        }
        if (!startTime.isBefore(endTime)) {
            throw new IllegalArgumentException("预约结束时间必须晚于开始时间");
        }
        if (Duration.between(startTime, endTime).toMinutes() != SLOT_MINUTES) {
            throw new IllegalArgumentException("预约时段固定为50分钟");
        }
        if (startTime.isBefore(WORK_START) || endTime.isAfter(WORK_END)) {
            throw new IllegalArgumentException("预约时间需在08:00至21:00之间");
        }
        if (appointmentDate.equals(today) && startTime.isBefore(LocalTime.now().plusMinutes(15))) {
            throw new IllegalArgumentException("当天预约需至少提前15分钟提交");
        }
        if (!CONSULTATION_TYPES.contains(consultationType)) {
            throw new IllegalArgumentException("不支持的咨询方式");
        }
        CounselorProfile profile = findProfile(counselor.getUserId());
        List<String> supportedModes = parseCsv(profile == null ? null : profile.getConsultationModes());
        if (!supportedModes.isEmpty() && !supportedModes.contains(consultationType)) {
            throw new IllegalArgumentException("该疏导师暂不支持所选咨询方式");
        }

        boolean slotAvailable = listAvailableSlots(counselor.getUserId(), appointmentDate).stream()
                .anyMatch(slot -> slot.getStartTime().equals(startTime) && slot.getEndTime().equals(endTime));
        if (!slotAvailable) {
            throw new IllegalArgumentException("该时段不在疏导师可预约排班内，请重新选择");
        }

        Long conflictCount = appointmentMapper.selectCount(new LambdaQueryWrapper<CounselorAppointment>()
                .eq(CounselorAppointment::getCounselorId, counselor.getUserId())
                .eq(CounselorAppointment::getAppointmentDate, appointmentDate)
                .eq(CounselorAppointment::getStartTime, startTime)
                .in(CounselorAppointment::getStatus, ACTIVE_STATUSES));
        if (conflictCount != null && conflictCount > 0) {
            throw new IllegalArgumentException("该时间段已被预约，请选择其他时间");
        }

        Long userConflictCount = appointmentMapper.selectCount(new LambdaQueryWrapper<CounselorAppointment>()
                .eq(CounselorAppointment::getUserId, userId)
                .eq(CounselorAppointment::getAppointmentDate, appointmentDate)
                .eq(CounselorAppointment::getStartTime, startTime)
                .in(CounselorAppointment::getStatus, ACTIVE_STATUSES));
        if (userConflictCount != null && userConflictCount > 0) {
            throw new IllegalArgumentException("你在该时间段已有预约");
        }

        User visitor = userMapper.selectById(userId);
        LocalDateTime now = LocalDateTime.now();
        CounselorAppointment appointment = new CounselorAppointment();
        appointment.setUserId(userId);
        appointment.setCounselorId(counselor.getUserId());
        appointment.setAppointmentDate(appointmentDate);
        appointment.setStartTime(startTime);
        appointment.setEndTime(endTime);
        appointment.setConsultationType(consultationType);
        appointment.setTopic(request.getTopic().trim());
        appointment.setContactPreference(normalize(request.getContactPreference()));
        appointment.setUserNote(normalize(request.getUserNote()));
        appointment.setStatus("pending");
        appointment.setCreateTime(now);
        appointment.setUpdateTime(now);
        appointmentMapper.insert(appointment);

        notify(counselor.getUserId(), appointment.getId(), "appointment_created", "新的预约申请",
                displayName(visitor, "来访者") + "预约了 " + appointmentDate + " "
                        + startTime.format(TIME_FORMATTER) + " - " + endTime.format(TIME_FORMATTER)
                        + "，请及时确认。");
        return toVO(appointment, counselor, visitor);
    }

    @Override
    @Transactional
    public void cancelByUser(Long userId, Long appointmentId) {
        CounselorAppointment appointment = requireAppointment(appointmentId);
        if (!Objects.equals(appointment.getUserId(), userId)) {
            throw new ForbiddenException("无权操作该预约");
        }
        if (!ACTIVE_STATUSES.contains(appointment.getStatus())) {
            throw new IllegalArgumentException("当前预约状态不可取消");
        }
        appointment.setStatus("cancelled");
        appointment.setUserNote(appendNote(appointment.getUserNote(), "来访者取消预约"));
        appointment.setUpdateTime(LocalDateTime.now());
        appointmentMapper.updateById(appointment);
        notify(appointment.getCounselorId(), appointment.getId(), "appointment_cancelled", "来访者取消了预约",
                appointment.getAppointmentDate() + " " + appointment.getStartTime().format(TIME_FORMATTER)
                        + " 的预约已被来访者取消。");
    }

    @Override
    public List<AppointmentVO> listCounselorAppointments(Long counselorId, String status) {
        LambdaQueryWrapper<CounselorAppointment> wrapper = new LambdaQueryWrapper<CounselorAppointment>()
                .eq(CounselorAppointment::getCounselorId, counselorId)
                .orderByAsc(CounselorAppointment::getAppointmentDate)
                .orderByAsc(CounselorAppointment::getStartTime);
        if (StringUtils.hasText(status)) {
            wrapper.eq(CounselorAppointment::getStatus, status.trim());
        }
        return enrich(appointmentMapper.selectList(wrapper));
    }

    @Override
    @Transactional
    public void confirm(Long counselorId, Long appointmentId) {
        CounselorAppointment appointment = requireOwnedByCounselor(counselorId, appointmentId);
        if (!"pending".equals(appointment.getStatus())) {
            throw new IllegalArgumentException("仅待确认预约可以确认");
        }
        appointment.setStatus("confirmed");
        appointment.setUpdateTime(LocalDateTime.now());
        appointmentMapper.updateById(appointment);
        notify(appointment.getUserId(), appointment.getId(), "appointment_confirmed", "预约已确认",
                "你的预约已确认：" + appointment.getAppointmentDate() + " "
                        + appointment.getStartTime().format(TIME_FORMATTER) + " - "
                        + appointment.getEndTime().format(TIME_FORMATTER) + "，可在预约记录中进入沟通。");
        appointmentCommunicationService.openConversation(appointment.getId());
    }

    @Override
    @Transactional
    public void complete(Long counselorId, Long appointmentId) {
        CounselorAppointment appointment = requireOwnedByCounselor(counselorId, appointmentId);
        if (!"confirmed".equals(appointment.getStatus())) {
            throw new IllegalArgumentException("仅已确认预约可以标记完成");
        }
        appointment.setStatus("completed");
        appointment.setUpdateTime(LocalDateTime.now());
        appointmentMapper.updateById(appointment);
        notify(appointment.getUserId(), appointment.getId(), "appointment_completed", "预约已完成",
                "你与疏导师的本次预约已标记完成，感谢你的信任。");
    }

    @Override
    @Transactional
    public void cancelByCounselor(Long counselorId, Long appointmentId, String reason) {
        CounselorAppointment appointment = requireOwnedByCounselor(counselorId, appointmentId);
        if (!ACTIVE_STATUSES.contains(appointment.getStatus())) {
            throw new IllegalArgumentException("当前预约状态不可取消");
        }
        String cancelReason = StringUtils.hasText(reason) ? reason.trim() : "疏导师临时有安排，预约取消";
        appointment.setStatus("cancelled");
        appointment.setCounselorNote(cancelReason);
        appointment.setUpdateTime(LocalDateTime.now());
        appointmentMapper.updateById(appointment);
        notify(appointment.getUserId(), appointment.getId(), "appointment_cancelled", "预约已取消",
                "你的预约已被疏导师取消。原因：" + cancelReason);
    }

    @Override
    public CounselorProfileVO getCounselorProfile(Long counselorId) {
        User counselor = requireCounselor(counselorId);
        CounselorProfile profile = findProfile(counselorId);
        CounselorProfileVO vo = new CounselorProfileVO();
        vo.setCounselorId(counselorId);
        vo.setNickname(displayName(counselor, "心理疏导师"));
        vo.setAvatar(counselor.getAvatar());
        vo.setSpecialties(parseCsv(profile == null ? null : profile.getSpecialties()));
        vo.setIntroduction(profile == null ? null : profile.getIntroduction());
        vo.setExperienceYears(profile == null || profile.getExperienceYears() == null
                ? 0 : profile.getExperienceYears());
        vo.setConsultationModes(profile == null ? new ArrayList<>() : parseCsv(profile.getConsultationModes()));
        vo.setUpdateTime(profile == null ? null : profile.getUpdateTime());
        return vo;
    }

    @Override
    @Transactional
    public void updateCounselorProfile(Long counselorId, CounselorProfileRequest request) {
        requireCounselor(counselorId);
        CounselorProfile profile = findProfile(counselorId);
        LocalDateTime now = LocalDateTime.now();
        if (profile == null) {
            profile = new CounselorProfile();
            profile.setCounselorId(counselorId);
            profile.setCreateTime(now);
        }
        profile.setSpecialties(joinTokens(parseCsv(request.getSpecialties())));
        profile.setIntroduction(normalize(request.getIntroduction()));
        profile.setExperienceYears(request.getExperienceYears() == null ? 0 : request.getExperienceYears());
        List<String> modes = parseCsv(request.getConsultationModes()).stream()
                .filter(CONSULTATION_TYPES::contains).collect(Collectors.toList());
        profile.setConsultationModes(joinTokens(modes));
        profile.setUpdateTime(now);
        if (profile.getId() == null) {
            profileMapper.insert(profile);
        } else {
            profileMapper.updateById(profile);
        }
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getUserId, counselorId)
                .set(User::getSpecialties, IssueTypeCatalog.normalizeSpecialties(profile.getSpecialties())));
    }

    @Override
    public List<CounselorScheduleVO> listCounselorSchedule(Long counselorId) {
        requireCounselor(counselorId);
        return scheduleMapper.selectList(new LambdaQueryWrapper<CounselorSchedule>()
                        .eq(CounselorSchedule::getCounselorId, counselorId)
                        .orderByAsc(CounselorSchedule::getWeekday)
                        .orderByAsc(CounselorSchedule::getStartTime))
                .stream().map(this::toScheduleVO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void saveCounselorSchedule(Long counselorId, CounselorScheduleRequest request) {
        requireCounselor(counselorId);
        List<CounselorScheduleRequest.ScheduleItem> items = request.getItems() == null
                ? Collections.emptyList() : request.getItems();
        List<CounselorScheduleRequest.ScheduleItem> normalized = new ArrayList<>();
        for (CounselorScheduleRequest.ScheduleItem item : items) {
            LocalTime start = normalizeTime(item.getStartTime());
            LocalTime end = normalizeTime(item.getEndTime());
            if (!start.isBefore(end)) {
                throw new IllegalArgumentException("排班结束时间必须晚于开始时间");
            }
            if (start.isBefore(WORK_START) || end.isAfter(WORK_END)) {
                throw new IllegalArgumentException("排班时间需在08:00至21:00之间");
            }
            if (Duration.between(start, end).toMinutes() < SLOT_MINUTES) {
                throw new IllegalArgumentException("单个排班时段不能少于50分钟");
            }
            item.setStartTime(start);
            item.setEndTime(end);
            item.setEnabled(item.getEnabled() == null || item.getEnabled());
            normalized.add(item);
        }
        for (int weekday = 1; weekday <= 7; weekday++) {
            int currentWeekday = weekday;
            List<CounselorScheduleRequest.ScheduleItem> dayItems = normalized.stream()
                    .filter(item -> Objects.equals(item.getWeekday(), currentWeekday) && Boolean.TRUE.equals(item.getEnabled()))
                    .sorted(Comparator.comparing(CounselorScheduleRequest.ScheduleItem::getStartTime))
                    .collect(Collectors.toList());
            for (int i = 1; i < dayItems.size(); i++) {
                if (dayItems.get(i).getStartTime().isBefore(dayItems.get(i - 1).getEndTime())) {
                    throw new IllegalArgumentException("同一星期的排班时段不能重叠");
                }
            }
        }
        scheduleMapper.delete(new LambdaQueryWrapper<CounselorSchedule>()
                .eq(CounselorSchedule::getCounselorId, counselorId));
        LocalDateTime now = LocalDateTime.now();
        for (CounselorScheduleRequest.ScheduleItem item : normalized) {
            CounselorSchedule schedule = new CounselorSchedule();
            schedule.setCounselorId(counselorId);
            schedule.setWeekday(item.getWeekday());
            schedule.setStartTime(item.getStartTime());
            schedule.setEndTime(item.getEndTime());
            schedule.setEnabled(Boolean.TRUE.equals(item.getEnabled()) ? 1 : 0);
            schedule.setCreateTime(now);
            schedule.setUpdateTime(now);
            scheduleMapper.insert(schedule);
        }
    }

    @Override
    public List<AppointmentNotificationVO> listNotifications(Long recipientId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return notificationMapper.selectList(new LambdaQueryWrapper<AppointmentNotification>()
                        .eq(AppointmentNotification::getRecipientId, recipientId)
                        .orderByDesc(AppointmentNotification::getCreateTime)
                        .orderByDesc(AppointmentNotification::getId)
                        .last("LIMIT " + safeLimit))
                .stream().map(this::toNotificationVO).collect(Collectors.toList());
    }

    @Override
    public long unreadNotificationCount(Long recipientId) {
        return notificationMapper.selectCount(new LambdaQueryWrapper<AppointmentNotification>()
                .eq(AppointmentNotification::getRecipientId, recipientId)
                .eq(AppointmentNotification::getIsRead, false));
    }

    @Override
    public void markNotificationRead(Long recipientId, Long notificationId) {
        AppointmentNotification notification = notificationId == null ? null : notificationMapper.selectById(notificationId);
        if (notification == null || !Objects.equals(notification.getRecipientId(), recipientId)) {
            throw new ForbiddenException("无权操作该通知");
        }
        if (!Boolean.TRUE.equals(notification.getIsRead())) {
            notification.setIsRead(true);
            notificationMapper.updateById(notification);
        }
    }

    @Override
    public void markAllNotificationsRead(Long recipientId) {
        notificationMapper.update(null, new LambdaUpdateWrapper<AppointmentNotification>()
                .eq(AppointmentNotification::getRecipientId, recipientId)
                .eq(AppointmentNotification::getIsRead, false)
                .set(AppointmentNotification::getIsRead, true));
    }

    private List<AppointmentVO> enrich(List<CounselorAppointment> records) {
        if (records.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> userIds = records.stream()
                .flatMap(item -> Stream.of(item.getUserId(), item.getCounselorId()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getUserId, Function.identity()));
        return records.stream()
                .map(item -> toVO(item, users.get(item.getCounselorId()), users.get(item.getUserId())))
                .collect(Collectors.toList());
    }

    private AppointmentVO toVO(CounselorAppointment appointment, User counselor, User visitor) {
        AppointmentVO vo = new AppointmentVO();
        vo.setId(appointment.getId());
        vo.setUserId(appointment.getUserId());
        vo.setUserName(displayName(visitor, "来访者"));
        vo.setCounselorId(appointment.getCounselorId());
        vo.setCounselorName(displayName(counselor, "心理疏导师"));
        vo.setCounselorAvatar(counselor == null ? null : counselor.getAvatar());
        vo.setAppointmentDate(appointment.getAppointmentDate());
        vo.setStartTime(appointment.getStartTime());
        vo.setEndTime(appointment.getEndTime());
        vo.setConsultationType(appointment.getConsultationType());
        vo.setTopic(appointment.getTopic());
        vo.setContactPreference(appointment.getContactPreference());
        vo.setStatus(appointment.getStatus());
        vo.setUserNote(appointment.getUserNote());
        vo.setCounselorNote(appointment.getCounselorNote());
        vo.setCreateTime(appointment.getCreateTime());
        return vo;
    }

    private CounselorSummaryVO toCounselorSummary(User counselor, CounselorProfile profile, boolean configured) {
        CounselorSummaryVO vo = new CounselorSummaryVO();
        vo.setId(counselor.getUserId());
        vo.setUsername(counselor.getUsername());
        vo.setNickname(displayName(counselor, "心理疏导师"));
        vo.setAvatar(counselor.getAvatar());
        vo.setSpecialties(parseCsv(profile == null ? null : profile.getSpecialties()));
        vo.setIntroduction(profile == null ? null : profile.getIntroduction());
        vo.setExperienceYears(profile == null || profile.getExperienceYears() == null
                ? 0 : profile.getExperienceYears());
        vo.setConsultationModes(profile == null ? new ArrayList<>() : parseCsv(profile.getConsultationModes()));
        vo.setScheduleConfigured(configured);
        return vo;
    }

    private CounselorScheduleVO toScheduleVO(CounselorSchedule schedule) {
        CounselorScheduleVO vo = new CounselorScheduleVO();
        vo.setId(schedule.getId());
        vo.setWeekday(schedule.getWeekday());
        vo.setStartTime(schedule.getStartTime());
        vo.setEndTime(schedule.getEndTime());
        vo.setEnabled(Boolean.TRUE.equals(schedule.getEnabled()) || Objects.equals(schedule.getEnabled(), 1));
        return vo;
    }

    private AppointmentNotificationVO toNotificationVO(AppointmentNotification notification) {
        AppointmentNotificationVO vo = new AppointmentNotificationVO();
        vo.setId(notification.getId());
        vo.setAppointmentId(notification.getAppointmentId());
        vo.setType(notification.getType());
        vo.setTitle(notification.getTitle());
        vo.setContent(notification.getContent());
        vo.setIsRead(notification.getIsRead());
        vo.setCreateTime(notification.getCreateTime());
        return vo;
    }

    private void notify(Long recipientId, Long appointmentId, String type, String title, String content) {
        AppointmentNotification notification = new AppointmentNotification();
        notification.setRecipientId(recipientId);
        notification.setAppointmentId(appointmentId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setIsRead(false);
        notification.setCreateTime(LocalDateTime.now());
        notificationMapper.insert(notification);
    }

    private CounselorAppointment requireAppointment(Long appointmentId) {
        CounselorAppointment appointment = appointmentId == null ? null : appointmentMapper.selectById(appointmentId);
        if (appointment == null) {
            throw new IllegalArgumentException("预约记录不存在");
        }
        return appointment;
    }

    private CounselorAppointment requireOwnedByCounselor(Long counselorId, Long appointmentId) {
        CounselorAppointment appointment = requireAppointment(appointmentId);
        if (!Objects.equals(appointment.getCounselorId(), counselorId)) {
            throw new ForbiddenException("无权操作该预约");
        }
        return appointment;
    }

    private User requireCounselor(Long counselorId) {
        User counselor = counselorId == null ? null : userMapper.selectById(counselorId);
        if (counselor == null || !"counselor".equals(counselor.getRole())) {
            throw new IllegalArgumentException("心理疏导师不存在");
        }
        return counselor;
    }

    private void requireAvailableCounselor(User counselor) {
        if (counselor == null || !"counselor".equals(counselor.getRole())
                || !Objects.equals(counselor.getStatus(), 1)) {
            throw new IllegalArgumentException("该心理疏导师当前不可预约");
        }
    }

    private CounselorProfile findProfile(Long counselorId) {
        return profileMapper.selectOne(new LambdaQueryWrapper<CounselorProfile>()
                .eq(CounselorProfile::getCounselorId, counselorId));
    }

    private String displayName(User user, String fallback) {
        if (user == null) {
            return fallback;
        }
        return StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername();
    }

    private LocalTime normalizeTime(LocalTime time) {
        return time.withSecond(0).withNano(0);
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String appendNote(String note, String addition) {
        return StringUtils.hasText(note) ? note.trim() + "\n" + addition : addition;
    }

    private List<String> parseCsv(String value) {
        if (!StringUtils.hasText(value)) {
            return new ArrayList<>();
        }
        return Stream.of(value.split("[,，]"))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.toList());
    }

    private String joinTokens(List<String> tokens) {
        return tokens.isEmpty() ? null : String.join(",", tokens);
    }
}
