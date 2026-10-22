package com.mindbridge.controller;

import com.mindbridge.config.StompPrincipal;
import com.mindbridge.dto.AppointmentCallSignalRequest;
import com.mindbridge.service.AppointmentCallService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/** 预约语音/视频通话 WebSocket 信令入口。 */
@Controller
public class AppointmentCallWsController {

    @Autowired
    private AppointmentCallService appointmentCallService;

    @MessageMapping("/appointment-call/signal")
    public void signal(@Valid @Payload AppointmentCallSignalRequest request, Principal principal) {
        if (!(principal instanceof StompPrincipal stompPrincipal)) {
            throw new IllegalArgumentException("未登录，无法发起通话");
        }
        appointmentCallService.relay(stompPrincipal, request);
    }
}
