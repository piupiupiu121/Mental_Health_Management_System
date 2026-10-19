package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalTime;

/** 某一天可预约的具体时段。 */
@Data
public class AvailableSlotVO {

    private LocalTime startTime;
    private LocalTime endTime;
    private String label;
}
