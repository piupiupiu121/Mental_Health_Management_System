package com.mindbridge.service;

import com.mindbridge.dto.AppointmentCreateRequest;
import com.mindbridge.dto.CounselorProfileRequest;
import com.mindbridge.dto.CounselorScheduleRequest;
import com.mindbridge.vo.AppointmentNotificationVO;
import com.mindbridge.vo.AppointmentVO;
import com.mindbridge.vo.AvailableSlotVO;
import com.mindbridge.vo.CounselorProfileVO;
import com.mindbridge.vo.CounselorScheduleVO;
import com.mindbridge.vo.CounselorSummaryVO;

import java.time.LocalDate;
import java.util.List;

/** 心理疏导师预约服务。 */
public interface CounselorAppointmentService {

    List<CounselorSummaryVO> listCounselors();

    List<AvailableSlotVO> listAvailableSlots(Long counselorId, LocalDate date);

    List<AppointmentVO> listUserAppointments(Long userId);

    AppointmentVO create(Long userId, AppointmentCreateRequest request);

    void cancelByUser(Long userId, Long appointmentId);

    List<AppointmentVO> listCounselorAppointments(Long counselorId, String status);

    void confirm(Long counselorId, Long appointmentId);

    void complete(Long counselorId, Long appointmentId);

    void cancelByCounselor(Long counselorId, Long appointmentId, String reason);

    CounselorProfileVO getCounselorProfile(Long counselorId);

    void updateCounselorProfile(Long counselorId, CounselorProfileRequest request);

    List<CounselorScheduleVO> listCounselorSchedule(Long counselorId);

    void saveCounselorSchedule(Long counselorId, CounselorScheduleRequest request);

    List<AppointmentNotificationVO> listNotifications(Long recipientId, int limit);

    long unreadNotificationCount(Long recipientId);

    void markNotificationRead(Long recipientId, Long notificationId);

    void markAllNotificationsRead(Long recipientId);
}
