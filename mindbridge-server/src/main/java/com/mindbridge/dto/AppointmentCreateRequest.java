package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/** 来访者提交心理疏导师预约。 */
@Data
public class AppointmentCreateRequest {

    @NotNull(message = "请选择心理疏导师")
    private Long counselorId;

    @NotNull(message = "请选择预约日期")
    private LocalDate appointmentDate;

    @NotNull(message = "请选择预约开始时间")
    private LocalTime startTime;

    @NotNull(message = "请选择预约结束时间")
    private LocalTime endTime;

    @NotBlank(message = "请选择咨询方式")
    @Size(max = 32, message = "咨询方式过长")
    private String consultationType;

    @NotBlank(message = "请填写咨询主题")
    @Size(max = 500, message = "咨询主题不能超过500字")
    private String topic;

    @Size(max = 50, message = "联系方式偏好不能超过50字")
    private String contactPreference;

    @Size(max = 1000, message = "补充说明不能超过1000字")
    private String userNote;
}
