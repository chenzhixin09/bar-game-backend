package com.lb.handler;

import com.lb.message.WebSocketMsg;
import com.lb.message.enums.ModuleType;
import com.lb.service.imp.HallService;
import jakarta.websocket.Session;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

@Component
@Slf4j
public class HallHandler {

    @Autowired
    private HallService hallService;

    public WebSocketMsg<?> handle(WebSocketMsg<?> msg, WebSocketSession session) {

        switch (msg.getCmd()) {
            case ONLINE_LIST -> {
                return hallService.onlineList(msg, session);
            }


            default -> {
                log.warn("大厅模块不支持的指令：cmd={}, requestId={}", msg.getCmd(), msg.getRequestId());
                return WebSocketMsg.error(
                        msg.getRequestId(),
                        ModuleType.HALL,
                        msg.getCmd(),
                        400,
                        "不支持的指令：" + msg.getCmd()
                );
            }
        }
    }
}
