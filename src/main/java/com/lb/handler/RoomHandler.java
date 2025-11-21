package com.lb.handler;

import com.lb.message.VO.room.RoomVO;
import com.lb.message.WebSocketMsg;
import com.lb.message.enums.CmdType;
import com.lb.message.enums.ModuleType;
import com.lb.service.imp.RoomService;
import jakarta.websocket.Session;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

@Component
@Slf4j
public class RoomHandler {
    @Autowired
    private RoomService roomService;

    public WebSocketMsg<RoomVO> handle(WebSocketMsg<?> msg, WebSocketSession session) {
        switch (msg.getCmd()) {
            case ROOM_JOIN -> {
                return roomService.joinRoom(msg, session);
            }
            case ROOM_LEAVE -> {
                return roomService.leaveRoom(msg,session);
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
