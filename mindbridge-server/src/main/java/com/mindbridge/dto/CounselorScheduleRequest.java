package com.mindbridge.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** 疏导师每周排班保存请求。 */
@Data
public class CounselorScheduleRequest {

    @Valid
    @Size(max = 21, message = "单周排班不能超过21条")
    private List<ScheduleItem> items = new ArrayList<>();

    @Data
    public static class ScheduleItem {

        @NotNull(message = "请选择星期")
        @Min(value = 1, message = "星期值应为1至7")
        @Max(value = 7, message = "星期值应为1至7")
        private Integer weekday;

        @NotNull(message = "请选择开始时间")
        private LocalTime startTime;

        @NotNull(message = "请选择结束时间")
        private LocalTime endTime;

        private Boolean enabled = true;
    }
}
