package com.mindbridge.service;

import com.mindbridge.config.StompPrincipal;
import com.mindbridge.dto.AppointmentCallSignalRequest;

/** 预约语音/视频通话信令转发。 */
public interface AppointmentCallService {

    void relay(StompPrincipal principal, AppointmentCallSignalRequest request);
}
