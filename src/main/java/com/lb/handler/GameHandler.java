package com.lb.handler;

import com.lb.message.WebSocketMsg;
import com.lb.message.enums.ModuleType;
import com.lb.message.enums.CmdType;
import com.lb.service.imp.GameService;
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
        switch (msg.getCmd()) {
            // --------------- 游戏请求型命令 ---------------
            case START_GAME -> {
                return gameService.startGame(msg, session);
            }

            case PLAY_CARDS -> {
                return gameService.playCards(msg, session);
            }

            case CHALLENGE -> {
                return gameService.challenge(msg, session);
            }

            default -> {
                log.warn("游戏模块不支持的指令：cmd={}, requestId={}", msg.getCmd(), msg.getRequestId());
                return WebSocketMsg.error(
                        msg.getRequestId(),
                        ModuleType.GAME,
                        msg.getCmd(),
                        400,
                        "不支持的指令：" + msg.getCmd()
                );
            }
        }
    }
}
