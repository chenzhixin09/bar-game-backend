package com.lb.manager;

import com.lb.entity.room.Player;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.TextMessage;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * WebSocket连接管理器
 * 职责：管理WebSocket连接和玩家对象的映射关系，提供连接的增删改查功能
 * 注意：房间管理功能已移至RoomManager，此类只负责底层连接管理
 *
 * @author LiarBar
 * @version 1.0
 */
@Slf4j
@Component
public class ConnectionManager {

    // 核心数据结构：连接存储
    private final Map<String, WebSocketSession> connections = new ConcurrentHashMap<>();//连接id->websocket对象
    private final Map<String, Player> connectedPlayers = new ConcurrentHashMap<>();//连接id->玩家对象
    private final Map<Long, String> playerIdToConnectionId = new ConcurrentHashMap<>();//玩家id->连接id

    // 心跳检测
    private final ScheduledExecutorService heartbeatExecutor = Executors.newScheduledThreadPool(1);
    private static final long HEARTBEAT_INTERVAL = 30; // 秒
    private static final long CONNECTION_TIMEOUT = 300; // 5分钟超时

    /**
     * 初始化连接管理器
     */
    public ConnectionManager() {
        // 启动心跳检测任务
        startHeartbeatCheck();
        log.info("ConnectionManager初始化完成，心跳检测已启动");
    }

    // ==================== 连接管理核心方法 ====================

    /**
     * 添加新连接
     *
     * @param connectionId 连接ID（通常使用Session.getId()）
     * @param session WebSocket会话
     * @param player 玩家对象
     */
    public void addConnection(String connectionId, WebSocketSession session, Player player) {
        // 如果玩家已有连接，先移除旧连接
        if (playerIdToConnectionId.containsKey(player.getUserId())) {
            String oldConnectionId = playerIdToConnectionId.get(player.getUserId());
            removeConnection(oldConnectionId);
            log.info("玩家[{}]重复连接，移除旧连接: {}", player.getUserId(), oldConnectionId);
        }

        // 添加新连接
        connections.put(connectionId, session);
        connectedPlayers.put(connectionId, player);
        playerIdToConnectionId.put(player.getUserId(), connectionId);

        // 更新玩家状态
        player.setOnline();
        player.updateLastActiveTime();

        log.info("新连接建立: connectionId={}, userId={}, 用户状态={}",
                connectionId, player.getUserId(), player.getStatusDescription());
    }

    /**
     * 移除连接
     *
     * @param connectionId 连接ID
     * @return 被移除的玩家对象，如果连接不存在则返回null
     */
    public Player removeConnection(String connectionId) {
        Player player = connectedPlayers.remove(connectionId);
        if (player != null) {
            connections.remove(connectionId);
            playerIdToConnectionId.remove(player.getUserId());

            // 设置玩家为离线状态
            player.setOffline();

            log.info("连接移除: connectionId={}, userId={}", connectionId, player.getUserId());
        } else {
            connections.remove(connectionId); // 确保清理
        }

        return player;
    }

    /**
     * 获取连接
     *
     * @param connectionId 连接ID
     * @return WebSocket会话，如果不存在则返回null
     */
    public WebSocketSession getConnection(String connectionId) {
        return connections.get(connectionId);
    }

    /**
     * 根据用户ID获取连接
     *
     * @param userId 用户ID
     * @return WebSocket会话，如果不存在则返回null
     */
    public WebSocketSession getConnectionByUserId(Long userId) {
        String connectionId = playerIdToConnectionId.get(userId);
        return connectionId != null ? connections.get(connectionId) : null;
    }

    /**
     * 根据用户ID获取连接ID
     *
     * @param userId 用户ID
     * @return 连接ID，如果不存在则返回null
     */
    public String getConnectionIdByUserId(Long userId) {
        return playerIdToConnectionId.get(userId);
    }

    /**
     * 获取玩家对象
     *
     * @param connectionId 连接ID
     * @return 玩家对象，如果不存在则返回null
     */
    public Player getPlayer(String connectionId) {
        return connectedPlayers.get(connectionId);
    }

    /**
     * 根据用户ID获取玩家对象
     *
     * @param userId 用户ID
     * @return 玩家对象，如果不存在则返回null
     */
    public Player getPlayerByUserId(Long userId) {
        String connectionId = playerIdToConnectionId.get(userId);
        return connectionId != null ? connectedPlayers.get(connectionId) : null;
    }

    // ==================== 消息发送方法 ====================

    /**
     * 发送消息给指定连接
     *
     * @param connectionId 连接ID
     * @param message 消息内容
     * @return 是否发送成功
     */
    public boolean sendMessage(String connectionId, String message) {
        WebSocketSession session = connections.get(connectionId);
        if (session != null && session.isOpen()) {
            try {
                session.sendMessage(new TextMessage(message));
                return true;
            } catch (Exception e) {
                log.error("发送消息失败: connectionId={}, error={}", connectionId, e.getMessage());
                return false;
            }
        }
        return false;
    }

    /**
     * 发送消息给指定用户
     *
     * @param userId 用户ID
     * @param message 消息内容
     * @return 是否发送成功
     */
    public boolean sendMessageToUser(Long userId, String message) {
        String connectionId = playerIdToConnectionId.get(userId);
        return connectionId != null && sendMessage(connectionId, message);
    }

    /**
     * 广播消息给所有在线玩家
     *
     * @param message 消息内容
     * @return 成功发送的连接数量
     */
    public int broadcastToAll(String message) {
        int successCount = 0;

        for (Map.Entry<String, WebSocketSession> entry : connections.entrySet()) {
            WebSocketSession session = entry.getValue();
            if (session != null && session.isOpen()) {
                try {
                    session.sendMessage(new TextMessage(message));
                    successCount++;
                } catch (Exception e) {
                    log.error("广播消息失败: connectionId={}, error={}", entry.getKey(), e.getMessage());
                }
            }
        }

        return successCount;
    }

    // ==================== 统计和查询方法 ====================

    /**
     * 获取当前总连接数
     *
     * @return 在线连接数量
     */
    public int getTotalConnections() {
        return connections.size();
    }

    /**
     * 获取在线玩家数量
     *
     * @return 在线玩家数量
     */
    public int getOnlinePlayerCount() {
        return (int) connectedPlayers.values().stream()
                .filter(Player::isOnline)
                .count();
    }

    /**
     * 检查用户是否在线
     *
     * @param userId 用户ID
     * @return 是否在线
     */
    public boolean isUserOnline(Long userId) {
        String connectionId = playerIdToConnectionId.get(userId);
        if (connectionId != null) {
            WebSocketSession session = connections.get(connectionId);
            return session != null && session.isOpen();
        }
        return false;
    }

    /**
     * 获取所有在线玩家
     *
     * @return 在线玩家列表
     */
    public List<Player> getAllOnlinePlayers() {
        return connectedPlayers.values().stream()
                .filter(Player::isOnline)
                .toList();
    }

    /**
     * 获取连接统计信息
     *
     * @return 连接统计信息
     */
    public Map<String, Object> getConnectionStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalConnections", connections.size());
        stats.put("onlinePlayers", getOnlinePlayerCount());

        // 按状态统计玩家
        Map<String, Long> playerStats = new HashMap<>();
        connectedPlayers.values().stream()
                .filter(Player::isOnline)
                .forEach(player -> {
                    String status = player.getStatusDescription();
                    playerStats.put(status, playerStats.getOrDefault(status, 0L) + 1);
                });

        stats.put("playerStats", playerStats);
        stats.put("timestamp", LocalDateTime.now());

        return stats;
    }

    // ==================== 心跳检测方法 ====================

    /**
     * 启动心跳检测
     */
    private void startHeartbeatCheck() {
        heartbeatExecutor.scheduleAtFixedRate(
            this::checkHeartbeat,
            HEARTBEAT_INTERVAL,
            HEARTBEAT_INTERVAL,
            TimeUnit.SECONDS
        );
    }

    /**
     * 检查所有连接的心跳状态
     */
    private void checkHeartbeat() {
        LocalDateTime now = LocalDateTime.now();
        List<String> timeoutConnections = new ArrayList<>();

        for (Map.Entry<String, Player> entry : connectedPlayers.entrySet()) {
            String connectionId = entry.getKey();
            Player player = entry.getValue();

            // 检查连接是否超时
            if (player.isTimeout()) {
                timeoutConnections.add(connectionId);
                log.warn("连接超时: connectionId={}, userId={}, 最后活跃时间={}",
                        connectionId, player.getUserId(), player.getLastActiveTime());
            }
        }

        // 移除超时连接
        for (String connectionId : timeoutConnections) {
            removeConnection(connectionId);
        }

        if (!timeoutConnections.isEmpty()) {
            log.info("心跳检测完成，清理了{}个超时连接", timeoutConnections.size());
        }
    }

    /**
     * 更新玩家心跳时间
     *
     * @param userId 用户ID
     */
    public void updatePlayerHeartbeat(Long userId) {
        Player player = getPlayerByUserId(userId);
        if (player != null) {
            player.updateLastActiveTime();
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 清理所有连接（应用关闭时调用）
     */
    public void cleanup() {
        log.info("开始清理所有WebSocket连接，当前连接数: {}", connections.size());

        connections.values().forEach(session -> {
            try {
                if (session.isOpen()) {
                    session.close();
                }
            } catch (Exception e) {
                log.error("关闭连接时出错: {}", e.getMessage());
            }
        });

        connections.clear();
        connectedPlayers.clear();
        playerIdToConnectionId.clear();

        // 关闭心跳检测线程池
        heartbeatExecutor.shutdown();

        log.info("ConnectionManager清理完成");
    }

    /**
     * 获取连接详细信息（用于调试）
     *
     * @param connectionId 连接ID
     * @return 连接详细信息
     */
    public Map<String, Object> getConnectionInfo(String connectionId) {
        Map<String, Object> info = new HashMap<>();

        WebSocketSession session = connections.get(connectionId);
        Player player = connectedPlayers.get(connectionId);

        if (session != null) {
            info.put("sessionId", session.getId());
            info.put("isOpen", session.isOpen());
        }

        if (player != null) {
            info.put("userId", player.getUserId());
            info.put("status", player.getStatusDescription());
            info.put("location", player.getLocationDescription());
            info.put("isOnline", player.isOnline());
            info.put("lastActiveTime", player.getLastActiveTime());
        }

        return info;
    }
}