package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalTime;

/** 疏导师排班展示项。 */
@Data
public class CounselorScheduleVO {

    private Long id;
    private Integer weekday;
    private LocalTime startTime;
    private LocalTime endTime;
    private Boolean enabled;
}
