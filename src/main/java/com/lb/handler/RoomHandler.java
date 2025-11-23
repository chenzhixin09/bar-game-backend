package com.lb.handler;

import com.lb.message.WebSocketMsg;
import com.lb.message.enums.ModuleType;
import com.lb.service.imp.RoomService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

@Component
@Slf4j
public class RoomHandler {
    @Autowired
    private RoomService roomService;

    public WebSocketMsg<?> handle(WebSocketMsg<?> msg, WebSocketSession session) {
        switch (msg.getCmd()) {
            case ROOM_JOIN -> {
                return roomService.joinRoom(msg, session);
            }
            case ROOM_LEAVE -> {
                return roomService.leaveRoom(msg,session);
            }
            case PLAYER_PREPARE -> {
                return roomService.playerPrepare(msg, session);
            }
            case PLAYER_CANCEL_PREPARE -> {
                return roomService.playerCancelPrepare(msg, session);
            }
            // WebRTC 语音通话相关命令
            case WEBRTC_OFFER -> {
                return roomService.handleWebRTCOffer(msg, session);
            }
            case WEBRTC_ANSWER -> {
                return roomService.handleWebRTCAnswer(msg, session);
            }
            case WEBRTC_ICE_CANDIDATE -> {
                return roomService.handleWebRTCIceCandidate(msg, session);
            }
            default -> {
                log.warn("房间模块不支持的指令：cmd={}, requestId={}", msg.getCmd(), msg.getRequestId());
                return WebSocketMsg.error(
                        msg.getRequestId(),
                        ModuleType.ROOM,
                        msg.getCmd(),
                        400,
                        "不支持的指令：" + msg.getCmd()
                );
            }
        }
    }
}
