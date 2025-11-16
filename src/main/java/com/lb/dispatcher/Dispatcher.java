package com.lb.dispatcher;

import com.lb.handler.GameHandler;
import com.lb.handler.HallHandler;
import com.lb.handler.RoomHandler;
import com.lb.message.WebSocketMsg;
import jakarta.websocket.Session;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

@Component
@Slf4j
public class Dispatcher {

    @Autowired
    private HallHandler hallHandler;
    @Autowired
    private RoomHandler roomHandler;
    @Autowired
    private GameHandler gameHandler;


    /**
     * 按模块分发消息，返回需要响应给前端的消息
     * @return WebSocketMsg<?> 响应消息（成功/错误），null 表示无需响应
     */
    public WebSocketMsg<?> dispatch(WebSocketMsg<?> msg, WebSocketSession session) {

            // 按模块分发，返回响应消息
            switch (msg.getModule()) {
                case HALL -> {
                    return hallHandler.handle(msg, session);
                }
                case ROOM -> {
                    return roomHandler.handle(msg, session);
                }
                case GAME -> {
                    return gameHandler.handle(msg, session);
                }
                default -> {
                    log.warn("未知的模块类型：module={}", msg.getModule());
                    return WebSocketMsg.error(
                            msg.getRequestId(),
                            msg.getModule(),
                            msg.getCmd(),
                            400,
                            "不支持的业务模块：" + msg.getModule()
                    );
                }
                }
            }
    }