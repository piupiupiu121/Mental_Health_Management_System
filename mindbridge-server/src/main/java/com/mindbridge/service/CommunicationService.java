package com.mindbridge.service;

import com.mindbridge.config.StompPrincipal;
import com.mindbridge.vo.CommunicationDetailVO;
import com.mindbridge.vo.CommunicationMessageVO;
import com.mindbridge.vo.CommunicationThreadVO;

import java.util.List;

/**
 * 在线沟通服务（预警案例的疏导师-来访者实时沟通）
 */
public interface CommunicationService {

    /**
     * 获取某个预警的沟通详情（校验参与者身份）
     */
    CommunicationDetailVO getDetail(Long alertId, Long userId, String role);

    /**
     * 来访者端：我的沟通会话列表
     */
    List<CommunicationThreadVO> listVisitorThreads(Long userId);

    /**
     * 标记某预警沟通中“对方发来的消息”为已读
     * @return 本次标记已读的消息数
     */
    int markRead(Long alertId, Long userId, String role);

    /**
     * 当前用户未读消息数（来访者=疏导师来信，疏导师=来访者新回复）
     */
    int countUnread(Long userId, String role);

    /**
     * WebSocket 收到消息后：校验身份、落库并推送给双方
     */
    CommunicationMessageVO handleWsSend(Long alertId, StompPrincipal principal, String content);

    /**
     * 写入一条系统消息并实时推送（如转介升级、结案通知）
     */
    CommunicationMessageVO pushSystemMessage(Long alertId, String content);
}
