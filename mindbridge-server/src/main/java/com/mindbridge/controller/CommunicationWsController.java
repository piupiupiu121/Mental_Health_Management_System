package com.mindbridge.controller;

import com.mindbridge.config.StompPrincipal;
import com.mindbridge.dto.SendMessageRequest;
import com.mindbridge.service.CommunicationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/**
 * 在线沟通 WebSocket 控制器（STOMP）
 * 客户端发送：/app/comm/{alertId}/send，服务端落库后实时推送给沟通双方
 */
@Slf4j
@Controller
public class CommunicationWsController {

    @Autowired
    private CommunicationService communicationService;

    @MessageMapping("/comm/{alertId}/send")
    public void send(@DestinationVariable Long alertId,
                     @Payload SendMessageRequest request,
                     Principal principal) {
        if (!(principal instanceof StompPrincipal stompPrincipal)) {
            throw new IllegalArgumentException("未登录，无法发送消息");
        }
        communicationService.handleWsSend(alertId, stompPrincipal, request.getContent());
    }
}
