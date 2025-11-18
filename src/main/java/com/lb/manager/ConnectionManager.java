package com.lb.manager;

import com.lb.entity.room.Player;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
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
 * 职责：管理WebSocket连接，负责底层的连接生命周期管理
 * 注意：用户状态管理已移至UserStateManager，此类只负责连接管理
 *
 * @author LiarBar
 * @version 2.0
 */
@Slf4j
@Component
public class ConnectionManager {

    // 纯连接管理：只管理物理连接
    private final Map<String, WebSocketSession> connections = new ConcurrentHashMap<>(); // connectionId -> WebSocketSession

    // 用户状态管理器
    @Autowired
    private UserStateManager userStateManager;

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
     * 处理连接建立，将用户状态与连接关联
     *
     * @param connectionId 连接ID（通常使用Session.getId()）
     * @param session WebSocket会话
     * @param player 玩家对象
     * @return 是否为新连接，false表示重复连接
     */
    public boolean addConnection(String connectionId, WebSocketSession session, Player player) {
        // 1. 检查用户是否已有连接（重复连接）
        if (userStateManager.isUserOnline(player.getUserId())) {
            String oldConnectionId = userStateManager.getConnectionIdByUserId(player.getUserId());
            log.info("玩家[{}]重复连接，移除旧连接: {}", player.getUserId(), oldConnectionId);

            // 移除旧连接（但保留用户状态）
            removeConnection(oldConnectionId); //TODO此处进行了重复连接判断因此可以做重连挤下线功能
        }

        // 2. 添加物理连接
        connections.put(connectionId, session);

        // 3. 更新用户状态管理器
        userStateManager.addOrUpdateUserState(player.getUserId(), player);
        userStateManager.userOnline(player.getUserId(), connectionId);

        log.info("新连接建立: connectionId={}, userId={}, 状态={}",
                connectionId, player.getUserId(), player.getStatusDescription());

        return true;
    }

    /**
     * 移除连接
     * 处理连接断开，但保留用户状态
     *
     * @param connectionId 连接ID
     * @return 断开连接的用户ID，如果连接不存在则返回null
     */
    public Long removeConnection(String connectionId) {
        // 1. 移除物理连接
        connections.remove(connectionId);

        // 2. 通过用户状态管理器处理用户下线（保留状态）
        Long userId = userStateManager.userOffline(connectionId);

        if (userId != null) {
            log.info("连接移除: connectionId={}, userId={}", connectionId, userId);
        }

        return userId;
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
     * @return WebSocket会话，如果用户不在线则返回null
     */
    public WebSocketSession getConnectionByUserId(Long userId) {
        String connectionId = userStateManager.getConnectionIdByUserId(userId);
        return connectionId != null ? connections.get(connectionId) : null;
    }

    /**
     * 根据用户ID获取连接ID
     *
     * @param userId 用户ID
     * @return 连接ID，如果用户不在线则返回null
     */
    public String getConnectionIdByUserId(Long userId) {
        return userStateManager.getConnectionIdByUserId(userId);
    }

    /**
     * 获取玩家对象
     * 通过用户状态管理器获取，无论用户是否在线
     *
     * @param userId 用户ID
     * @return 玩家对象，如果不存在则返回null
     */
    public Player getPlayerByUserId(Long userId) {
        return userStateManager.getUserState(userId);
    }

    /**
     * 根据连接ID获取玩家对象
     *
     * @param connectionId 连接ID
     * @return 玩家对象，如果连接不存在则返回null
     */
    public Player getPlayerByConnectionId(String connectionId) {
        Long userId = userStateManager.getUserIdByConnectionId(connectionId);
        return userId != null ? userStateManager.getUserState(userId) : null;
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
        String connectionId = userStateManager.getConnectionIdByUserId(userId);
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
     * 委托给用户状态管理器
     *
     * @return 在线玩家数量
     */
    public int getOnlinePlayerCount() {
        return userStateManager.getOnlineUserCount();
    }

    /**
     * 检查用户是否在线
     * 委托给用户状态管理器
     *
     * @param userId 用户ID
     * @return 是否在线
     */
    public boolean isUserOnline(Long userId) {
        return userStateManager.isUserOnline(userId);
    }

    /**
     * 获取所有在线玩家
     * 委托给用户状态管理器
     *
     * @return 在线玩家列表
     */
    public List<Player> getAllOnlinePlayers() {
        return userStateManager.getAllOnlineUsers();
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
     * 委托给用户状态管理器处理超时检查
     */
    private void checkHeartbeat() {
        // 通过用户状态管理器查找超时用户
        List<Long> timeoutUsers = userStateManager.findTimeoutUsers(5); // 5分钟超时

        // 移除超时用户的连接
        for (Long userId : timeoutUsers) {
            String connectionId = userStateManager.getConnectionIdByUserId(userId);
            if (connectionId != null) {
                log.warn("连接超时: userId={}, connectionId={}", userId, connectionId);
                removeConnection(connectionId);
            }
        }

        if (!timeoutUsers.isEmpty()) {
            log.info("心跳检测完成，清理了{}个超时连接", timeoutUsers.size());
        }
    }

    /**
     * 更新玩家心跳时间
     * 委托给用户状态管理器处理
     *
     * @param userId 用户ID
     */
    public void updatePlayerHeartbeat(Long userId) {
        Player player = userStateManager.getUserState(userId);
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

        // 清理用户状态管理器
        userStateManager.cleanup();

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
        Long userId = userStateManager.getUserIdByConnectionId(connectionId);

        if (session != null) {
            info.put("sessionId", session.getId());
            info.put("isOpen", session.isOpen());
        }

        if (userId != null) {
            // 通过用户状态管理器获取详细信息
            Map<String, Object> userInfo = userStateManager.getUserInfo(userId);
            info.putAll(userInfo);
        }

        return info;
    }
}