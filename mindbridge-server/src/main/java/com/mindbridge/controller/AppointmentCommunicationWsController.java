package com.mindbridge.controller;

import com.mindbridge.config.StompPrincipal;
import com.mindbridge.dto.SendMessageRequest;
import com.mindbridge.service.AppointmentCommunicationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/** 预约在线沟通 WebSocket 控制器。 */
@Controller
public class AppointmentCommunicationWsController {

    @Autowired
    private AppointmentCommunicationService communicationService;

    @MessageMapping("/appointment-comm/{appointmentId}/send")
    public void send(@DestinationVariable Long appointmentId,
                     @Payload SendMessageRequest request,
                     Principal principal) {
        if (!(principal instanceof StompPrincipal stompPrincipal)) {
            throw new IllegalArgumentException("未登录，无法发送消息");
        }
        communicationService.handleWsSend(appointmentId, stompPrincipal, request.getContent());
    }
}
