package com.lb.service.imp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lb.entity.Player;
import com.lb.entity.Room;
import com.lb.entity.game.Game;
import com.lb.manager.ConnectionManager;
import com.lb.manager.GameManager;
import com.lb.manager.RoomManager;
import com.lb.message.WebSocketMsg;
import com.lb.message.dto.game.StartGameRequest;
import com.lb.message.vo.game.StartGameVO;
import com.lb.message.enums.CmdType;
import com.lb.message.enums.ModuleType;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;

@Component
@Slf4j
public class GameService {

    @Resource
    private GameManager gameManager;

    @Resource
    private RoomManager roomManager;

    @Resource
    private ConnectionManager connectionManager;

    @Resource
    private ObjectMapper objectMapper;

    /**
     * 向游戏内所有玩家广播消息
     * @param gameId 游戏ID
     * @param message 要广播的消息
     * @return 成功发送的消息数量
     */
    public int broadcastToGame(Long gameId, WebSocketMsg<?> message) {
        try {
            // 获取游戏实例
            Game game = gameManager.getGame(gameId);
            if (game == null) {
                log.warn("游戏不存在，无法广播消息：gameId={}", gameId);
                return 0;
            }

            // 获取游戏中所有玩家ID
            List<Long> playerIds = gameManager.getGamePlayers(gameId);
            if (playerIds.isEmpty()) {
                log.warn("游戏中没有玩家，无法广播消息：gameId={}", gameId);
                return 0;
            }

            // 将消息序列化为JSON字符串
            String jsonMessage = objectMapper.writeValueAsString(message);
            int successCount = 0;

            // 向游戏中每个在线玩家发送消息
            for (Long playerId : playerIds) {
                if (connectionManager.isUserOnline(playerId)) {
                    boolean success = connectionManager.sendMessageToUser(playerId, jsonMessage);
                    if (success) {
                        successCount++;
                    } else {
                        log.warn("向游戏内玩家发送消息失败：gameId={}, playerId={}", gameId, playerId);
                    }
                } else {
                    log.warn("玩家离线，跳过发送：gameId={}, playerId={}", gameId, playerId);
                }
            }

            log.info("向游戏广播消息完成：gameId={}, 成功发送数={}, 目标玩家数={}",
                    gameId, successCount, playerIds.size());

            return successCount;

        } catch (Exception e) {
            log.error("向游戏广播消息失败：gameId={}, error={}", gameId, e.getMessage(), e);
            return 0;
        }
    }

    /**
     * 开始游戏
     * @param msg WebSocket消息
     * @param session WebSocket会话
     * @return 响应消息
     */
    public WebSocketMsg<?> startGame(WebSocketMsg<?> msg, WebSocketSession session) {
        try {
            // 解析请求数据
            StartGameRequest request = (StartGameRequest) msg.getData();
            if (request == null || request.getRoomId() == null) {
                return WebSocketMsg.error(
                        msg.getRequestId(),
                        ModuleType.GAME,
                        msg.getCmd(),
                        400,
                        "房间ID不能为空"
                );
            }

            Long roomId = request.getRoomId();

            // 从连接中获取用户信息
            Player currentPlayer = connectionManager.getPlayerByConnectionId(session.getId());
            if (currentPlayer == null) {
                return WebSocketMsg.error(msg.getRequestId(), ModuleType.GAME, CmdType.START_GAME,
                        401, "用户未认证或连接无效");
            }
            Long userId = currentPlayer.getUserId();

            Room currentRoom = roomManager.getRoomInfo(roomId);

             if (currentRoom == null) {
                 return WebSocketMsg.error(
                         msg.getRequestId(),
                         ModuleType.GAME,
                         msg.getCmd(),
                         404,
                         "房间不存在"
                 );
             }

             if (!roomManager.isPlayerInRoom(userId)) {
                 return WebSocketMsg.error(
                         msg.getRequestId(),
                         ModuleType.GAME,
                         msg.getCmd(),
                         403,
                         "您不在此房间中"
                 );
             }

             if (currentRoom.isOwner(userId)) {
                 return WebSocketMsg.error(
                         msg.getRequestId(),
                         ModuleType.GAME,
                         msg.getCmd(),
                         403,
                         "只有房主可以开始游戏"
                 );
             }


            if (!currentRoom.areAllPlayersReady()) {
                return WebSocketMsg.error(
                        msg.getRequestId(),
                        ModuleType.GAME,
                        msg.getCmd(),
                        400,
                        "还有玩家未准备，无法开始游戏"
                );
            }

            // 校验房间内玩家数量是否足够开始游戏（至少需要2个玩家）
            if (currentRoom.getCurrentPlayerCount() < 2) {
                return WebSocketMsg.error(
                        msg.getRequestId(),
                        ModuleType.GAME,
                        msg.getCmd(),
                        400,
                        "房间内玩家数量不足，至少需要2个玩家才能开始游戏"
                );
            }


             if (gameManager.roomExists(roomId)) {
                 return WebSocketMsg.error(
                         msg.getRequestId(),
                         ModuleType.GAME,
                         msg.getCmd(),
                         400,
                         "游戏已经开始了"
                 );
             }

            // 使用GameManager创建游戏实例
            Game game = gameManager.createGame(roomId);
            if (game == null) {
                return WebSocketMsg.error(
                        msg.getRequestId(),
                        ModuleType.GAME,
                        msg.getCmd(),
                        500,
                        "创建游戏失败"
                );
            }
            game.startGame();

            // 构建广播数据给房间内所有玩家
            StartGameVO broadcastVO = new StartGameVO();
            broadcastVO.setGameId(game.getGameId());
            broadcastVO.setGamePlayers(game.getPlayers());
            broadcastVO.setRound(game.getCurrentRound());

            // 广播游戏开始消息给房间内所有玩家
            WebSocketMsg<StartGameVO> broadcastMsg = WebSocketMsg.push(
                    ModuleType.GAME,
                    CmdType.GAME_STARTED,
                    broadcastVO
            );

            // 向游戏内所有玩家广播游戏开始消息
            int broadcastCount = broadcastToGame(game.getGameId(), broadcastMsg);
            log.info("游戏开始广播完成，成功发送消息数: {}", broadcastCount);

            log.info("游戏开始成功，房间ID: {}, 游戏ID: {}, 玩家数: {}",
                    roomId, game.getGameId(), game.getPlayers().size());

            // 返回简单的成功响应给请求者，不需要data数据
            return null;

        } catch (Exception e) {
            log.error("开始游戏失败: ", e);
            return WebSocketMsg.error(
                    msg.getRequestId(),
                    ModuleType.GAME,
                    msg.getCmd(),
                    500,
                    "开始游戏失败: " + e.getMessage()
            );
        }
    }

    /**
     * 玩家出牌
     * @param msg WebSocket消息
     * @param session WebSocket会话
     * @return 响应消息
     */
    public WebSocketMsg<?> playCards(WebSocketMsg<?> msg, WebSocketSession session) {
        return null;
    }

    /**
     * 玩家质疑
     * @param msg WebSocket消息
     * @param session WebSocket会话
     * @return 响应消息
     */
    public WebSocketMsg<?> challenge(WebSocketMsg<?> msg, WebSocketSession session) {
        return null;
    }
}
