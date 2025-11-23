package com.lb.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lb.dispatcher.Dispatcher;
import com.lb.entity.UserEntity;
import com.lb.entity.Player;
import com.lb.manager.ConnectionManager;
import com.lb.mapper.UserMapper;
import com.lb.message.vo.hall.OnlineListResponse;
import com.lb.message.WebSocketMsg;
import com.lb.message.enums.CmdType;
import com.lb.message.enums.ModuleType;
import com.lb.service.imp.RoomService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 游戏WebSocket端点
 * 负责处理WebSocket连接的建立、关闭和消息传递
 * 用户身份通过Spring Security在握手时验证，用户信息存储在会话属性中
 *
 * 例如：ws://localhost:8080/api/game
 */
@Slf4j
@Component
public class GlobalSocketEndpoint extends TextWebSocketHandler {

    // 静态变量，用于在WebSocket端点中访问Spring管理的Bean
    private static UserMapper userMapper;
    private static ConnectionManager connectionManager;
    private static RoomService roomService;
    private static ObjectMapper objectMapper = new ObjectMapper();

    @Resource
    private Dispatcher dispatcher;

    /**
     * Spring依赖注入 - 通过setter方法注入UserMapper
     */
    @Autowired
    public void setUserMapper(UserMapper userMapper) {
        GlobalSocketEndpoint.userMapper = userMapper;
    }

    @Autowired
    public void setRoomService(RoomService roomService) {
        GlobalSocketEndpoint.roomService = roomService;
    }

    /**
     * Spring依赖注入 - 通过setter方法注入ConnectionManager
     */
    @Autowired
    public void setConnectionManager(ConnectionManager connectionManager) {
        GlobalSocketEndpoint.connectionManager = connectionManager;
    }

    /**
     * 连接建立时调用
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Long userId = getUserIdFromSession(session);
        log.info("新的WebSocket连接建立: sessionId={}, userId={}", session.getId(), userId);

        if (userId == null) {
            log.warn("无法获取用户ID，关闭连接");
            session.close(CloseStatus.NOT_ACCEPTABLE.withReason("未授权访问"));
            return;
        }

        try {
            // 1. 验证用户ID有效性
            UserEntity user = validateUser(userId);
            if (user == null) {
                log.warn("无效的用户ID: {}", userId);
                sendErrorMessage(session, "无效的用户ID");
                session.close(CloseStatus.NOT_ACCEPTABLE.withReason("无效的用户ID"));
                return;
            }

            // 2. 创建Player对象
            Player player = createOrUpdatePlayer(userId, user); //关键逻辑，此处判断用户是重连还是首次连接
            if (player == null) {
                log.error("创建Player对象失败: userId={}", userId);
                sendErrorMessage(session, "创建玩家对象失败");
                session.close(CloseStatus.NOT_ACCEPTABLE.withReason("创建玩家对象失败"));
                return;
            }

            // 3. 使用ConnectionManager管理连接
            String connectionId = session.getId();
            connectionManager.addConnection(connectionId, session, player);//无论是重连还是新建连接都是

            // 4. 向当前连接发送欢迎消息
            sendWelcomeMessage(session, user);

            // 5. 广播所有在线用户信息给所有连接的客户端
            broadcastAllOnlineUsers();

            log.info("WebSocket连接成功建立并管理: userId={}, connectionId={}", userId, connectionId);

        } catch (Exception e) {
            log.error("处理WebSocket连接时发生异常: userId={}, error={}", userId, e.getMessage(), e);
            try {
                sendErrorMessage(session, "连接处理异常: " + e.getMessage());
                session.close(CloseStatus.SERVER_ERROR.withReason("连接处理异常"));
            } catch (IOException ioException) {
                log.error("关闭异常连接时出错: {}", ioException.getMessage());
            }
        }
    }

    /**
     * 连接关闭时调用
     * 处理断线，但保留玩家状态以支持重连
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        Long userId = getUserIdFromSession(session);
        log.info("WebSocket连接关闭: sessionId={}, userId={}, status={}", session.getId(), userId, status);

        try {
            String connectionId = session.getId();

            // 移除连接，但用户状态保留在UserStateManager中
            roomService.leaveRoom(WebSocketMsg.response("null",ModuleType.ROOM,CmdType.ROOM_LEAVE,null),session);
            Long disconnectedUserId = connectionManager.removeConnection(connectionId);

            if (disconnectedUserId != null) {
                log.info("玩家断线: userId={}, 状态保留", disconnectedUserId);
            }

            // 广播更新后的在线用户列表
            broadcastAllOnlineUsers();

        } catch (Exception e) {
            log.error("处理WebSocket连接关闭时发生异常: userId={}, error={}", userId, e.getMessage(), e);
        }
    }

    /**
     * 接收到消息时调用
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        Long userId = getUserIdFromSession(session);
        String messageContent = message.getPayload();
        log.debug("收到WebSocket消息: userId={}, message={}", userId, messageContent);

        try {
            // 更新玩家心跳时间
            if (userId != null) {
                connectionManager.updatePlayerHeartbeat(userId);
            }

            // 解析消息类型并处理
            WebSocketMsg<?> msg;
            try {
                msg = objectMapper.readValue(messageContent, WebSocketMsg.class);
            } catch (Exception parseException) {
                // 捕获消息解析错误，可能是未知的命令类型
                log.warn("收到无法解析的消息，可能是未实现的功能: userId={}, message={}", userId, messageContent);
                // 对于未知消息，只记录警告日志，不返回错误给客户端，避免前端处理复杂化
                return;
            }

            WebSocketMsg<?> res = dispatcher.dispatch(msg, session);
            if(res != null) {
                sendMessage(session, res);
            }


        } catch (Exception e) {
            log.error("处理WebSocket消息时发生异常: userId={}, error={}", userId, e.getMessage(), e);
            try {
                sendErrorMessage(session, "消息处理异常: " + e.getMessage());
            } catch (IOException ioException) {
                log.error("发送错误消息失败: {}", ioException.getMessage());
            }
        }
    }

    /**
     * 发生错误时调用
     */
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        Long userId = getUserIdFromSession(session);
        log.error("WebSocket连接发生错误: sessionId={}, userId={}, error={}",
                 session.getId(), userId, exception.getMessage(), exception);

        try {
            // 清理连接资源
            String connectionId = session.getId();
            connectionManager.removeConnection(connectionId);

            // 广播更新后的在线用户列表
            broadcastAllOnlineUsers();

        } catch (Exception e) {
            log.error("处理WebSocket错误时发生异常: userId={}, error={}", userId, e.getMessage(), e);
        }
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 从WebSocket会话中获取用户ID
     * 用户信息在握手时通过拦截器存储在会话属性中
     */
    private Long getUserIdFromSession(WebSocketSession session) {
        try {
            // 优先从会话属性中获取用户ID（在握手时设置）
            Object userIdAttr = session.getAttributes().get("userId");
            if (userIdAttr != null) {
                try {
                    return Long.parseLong(userIdAttr.toString());
                } catch (NumberFormatException e) {
                    log.warn("会话属性中的userId不是有效数字: {}", userIdAttr);
                }
            }

            // 如果没有用户ID，尝试获取用户名并查询数据库
            Object usernameAttr = session.getAttributes().get("username");
            if (usernameAttr != null) {
                String username = usernameAttr.toString();
                UserEntity user = userMapper.findByEmail(username);
                if (user != null) {
                    return user.getId();
                }
            }

            // 兜底方案：如果会话属性中没有，尝试从Spring Security上下文获取
            SecurityContext context = SecurityContextHolder.getContext();
            Authentication authentication = context.getAuthentication();
            if (authentication != null && authentication.isAuthenticated()) {
                String username = authentication.getName();
                // 根据用户名（邮箱）查询用户ID
                UserEntity user = userMapper.findByEmail(username);
                if (user != null) {
                    return user.getId();
                }
            }

            log.warn("无法从会话中获取用户ID");
            return null;
        } catch (Exception e) {
            log.error("获取用户ID时发生异常: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 验证用户有效性
     */
    private UserEntity validateUser(Long userId) {
        if (userId == null) {
            log.warn("用户ID为空");
            return null;
        }

        try {
            UserEntity user = userMapper.selectById(userId);
            if (user == null) {
                log.warn("用户不存在: userId={}", userId);
                return null;
            }
            return user;
        } catch (Exception e) {
            log.error("查询用户时发生异常: userId={}, error={}", userId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 创建或更新Player对象
     * 支持断线重连：保留原有状态，只更新连接相关状态
     */
    private Player createOrUpdatePlayer(Long userId, UserEntity user) {
        try {
            Player player = connectionManager.getPlayerByUserId(userId);

            if (player == null) {
                // 首次连接：创建新的Player对象
                player = new Player();
                player.setUserId(userId);
                player.setUsername(user.getUsername());
                player.setNickName(user.getName());
                player.enterLobby(); // 进入大厅
                log.info("创建新的Player对象: userId={}, username={}", userId, user.getUsername());
            } else {
                // 断线重连：保留原有状态，只更新连接状态和基本信息
                log.info("断线重连: userId={}, username={}, 原状态={}, 房间ID={}",
                        userId, user.getUsername(), player.getStatusDescription(), player.getRoomId());

                // 更新用户名等可能变化的信息
                player.setUsername(user.getUsername());
                player.setNickName(user.getName());

                // 设置为在线状态，但保留其他状态（房间、游戏等）
                player.setOnline();
                player.updateLastActiveTime();
            }

            return player;
        } catch (Exception e) {
            log.error("创建或更新Player对象时发生异常: userId={}, error={}", userId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 发送欢迎消息给新连接的客户端
     */
    private void sendWelcomeMessage(WebSocketSession session, UserEntity user) throws IOException {
        Map<String, Object> welcomeMessage = new HashMap<>();
        welcomeMessage.put("type", "welcome");
        welcomeMessage.put("message", "欢迎连接到游戏服务器！");
        welcomeMessage.put("user", Map.of(
            "id", user.getId(),
            "email", user.getEmail(),
            "username", user.getUsername(),
            "timestamp", LocalDateTime.now().toString()
        ));

        sendMessage(session, welcomeMessage);
    }

    /**
     * 广播所有在线用户名
     */
    private void broadcastAllOnlineUsers() {
        try {
            // 获取所有在线玩家
            List<Player> onlinePlayers = connectionManager.getAllOnlinePlayers();

            // 构建在线用户数据
            List<OnlineListResponse.OnlineUserVO> onlineUserData = onlinePlayers.stream()
                .filter(player -> player.getUsername() != null && !player.getUsername().trim().isEmpty())
                .map(player -> {
                    OnlineListResponse.OnlineUserVO userInfo = new OnlineListResponse.OnlineUserVO();
                    userInfo.setUserId(player.getUserId());
                    userInfo.setUsername(player.getUsername());
                    userInfo.setStatus(player.getStatusDescription());
                    userInfo.setLocation(player.getLocationDescription());
                    userInfo.setNickName(player.getNickName());
                    return userInfo;
                })
                .collect(Collectors.toList());

            // 构建业务数据体
            OnlineListResponse data = new OnlineListResponse();
            data.setOnlineCount(onlineUserData.size());
            data.setOnlineUsers(onlineUserData);

            // 使用 WebSocketMsg 构建广播消息
            WebSocketMsg<OnlineListResponse> broadcastMessage = WebSocketMsg.push(
                ModuleType.HALL,
                CmdType.ONLINE_LIST,
                data
            );

            // 使用ConnectionManager的broadcastToAll方法发送给所有连接的客户端
            String messageJson = objectMapper.writeValueAsString(broadcastMessage);
            int successCount = connectionManager.broadcastToAll(messageJson);

            log.info("广播在线用户名列表完成: 在线人数={}, 成功发送数量={}",
                    onlineUserData.size(), successCount);

        } catch (Exception e) {
            log.error("广播在线用户名列表时发生异常: error={}", e.getMessage(), e);
        }
    }

    /**
     * 发送消息给指定会话
     */
    private void sendMessage(WebSocketSession session, Object message) throws IOException {
        if (session != null && session.isOpen()) {
            String messageJson = objectMapper.writeValueAsString(message);
            session.sendMessage(new TextMessage(messageJson));
        }
    }

    /**
     * 发送错误消息给指定会话
     */
    private void sendErrorMessage(WebSocketSession session, String errorMessage) throws IOException {
        Map<String, Object> errorResponse = new HashMap<>();
        errorResponse.put("type", "error");
        errorResponse.put("message", errorMessage);
        errorResponse.put("timestamp", LocalDateTime.now().toString());

        sendMessage(session, errorResponse);
    }

    @Override
    public boolean supportsPartialMessages() {
        return false;
    }
}