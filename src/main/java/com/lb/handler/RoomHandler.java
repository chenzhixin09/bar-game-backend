package com.lb.handler;

import com.lb.message.WebSocketMsg;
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

    public WebSocketMsg<?> handle(WebSocketMsg<?> msg, WebSocketSession session) {
//        switch (msg.getCmd()) {
//            case ENTER -> roomService.enter(msg, session);
//            case LEAVE -> roomService.leave(msg, session);
//            case READY -> roomService.ready(msg, session);
//            default -> log.warn("Unknown ROOM cmd: {}", msg.getCmd());
//        }
        return msg;
    }
}
