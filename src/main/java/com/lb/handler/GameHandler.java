package com.lb.handler;

import com.lb.message.WebSocketMsg;
import com.lb.service.imp.GameService;
import jakarta.websocket.Session;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

@Component
@Slf4j
public class GameHandler {
    @Autowired
    private GameService gameService;

    public WebSocketMsg<?> handle(WebSocketMsg<?> msg, WebSocketSession session) {
//        switch (msg.getCmd()) {
//            case START -> gameService.start(msg, session);
//            case ACTION -> gameService.action(msg, session);
//            case RESULT -> gameService.result(msg, session);
//            default -> log.warn("Unknown GAME cmd: {}", msg.getCmd());
//        }
        return msg;
    }
}
