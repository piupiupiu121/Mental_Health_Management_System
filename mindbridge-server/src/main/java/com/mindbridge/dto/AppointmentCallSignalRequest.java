package com.mindbridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

/** 预约语音/视频通话的 WebRTC 信令。 */
@Data
public class AppointmentCallSignalRequest {

    @NotNull(message = "预约ID不能为空")
    private Long appointmentId;

    /** invite / accept / offer / answer / ice / reject / busy / end */
    @NotBlank(message = "信令类型不能为空")
    private String type;

    /** SDP 或 ICE candidate 等 WebRTC 负载。 */
    private Map<String, Object> payload;
}
