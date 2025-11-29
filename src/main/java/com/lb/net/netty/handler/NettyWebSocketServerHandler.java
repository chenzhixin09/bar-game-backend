package com.lb.net.netty.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lb.dispatcher.Dispatcher;
import com.lb.entity.UserEntity;
import com.lb.entity.Player;
import com.lb.manager.ConnectionManager;
import com.lb.mapper.UserMapper;
import com.lb.net.netty.context.NettyConnectionContext;
import com.lb.net.netty.auth.HandshakeAuthHandler;
import com.lb.net.ConnectionContext;
import com.lb.message.WebSocketMsg;
import com.lb.message.enums.CmdType;
import com.lb.message.enums.ModuleType;
import com.lb.service.imp.RoomService;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.ChannelHandler.Sharable;
import io.netty.handler.codec.http.websocketx.*;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler.HandshakeComplete;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Netty WebSocket服务器处理器
 * 处理WebSocket连接的建立、关闭和消息传递
 *
 * @author LiarBar
 * @version 1.0
 */
@Slf4j
@Component
@Sharable
public class NettyWebSocketServerHandler extends SimpleChannelInboundHandler<WebSocketFrame> {

    // 静态变量，用于在处理器中访问Spring管理的Bean
    private  UserMapper userMapper;
    private  ConnectionManager connectionManager;
    private  RoomService roomService;
    private  Dispatcher dispatcher;
    private  final ObjectMapper objectMapper = new ObjectMapper();

    
    @Autowired
    public void setUserMapper(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Autowired
    public void setConnectionManager(ConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    @Autowired
    public void setRoomService(RoomService roomService) {
        this.roomService = roomService;
    }

    @Autowired
    public void setDispatcher(Dispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    
    /**
     * 通道非激活时调用 - 连接关闭
     */
    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        String channelId = ctx.channel().id().asShortText();
        Long userId = ctx.channel().attr(HandshakeAuthHandler.USER_ID_ATTR).get();
        ConnectionContext connectionContext = connectionManager.getConnection(ctx.channel().id().asShortText());

        log.info("WebSocket连接关闭: channelId={}, userId={}", channelId, userId);

        handleConnectionDisconnection(channelId, userId, connectionContext);

        super.channelInactive(ctx);
    }

    /**
     * 读取消息
     */
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, WebSocketFrame frame) throws Exception {
        String channelId = ctx.channel().id().asShortText();
        Long userId = ctx.channel().attr(HandshakeAuthHandler.USER_ID_ATTR).get();

        // 处理不同类型的WebSocket帧
        if (frame instanceof TextWebSocketFrame) {
            handleTextMessage(ctx, (TextWebSocketFrame) frame, userId);
        } else if (frame instanceof PongWebSocketFrame) {
            handlePongFrame(ctx, (PongWebSocketFrame) frame);
        } else if (frame instanceof CloseWebSocketFrame) {
            handleCloseFrame(ctx, (CloseWebSocketFrame) frame);
        }
        else {
            log.warn("不支持的WebSocket帧类型: {}, channelId={}", frame.getClass().getSimpleName(), channelId);
            ctx.close();
        }
    }

    /**
     * 异常处理
     */
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        String channelId = ctx.channel().id().asShortText();
        Long userId = ctx.channel().attr(HandshakeAuthHandler.USER_ID_ATTR).get();

        log.error("WebSocket连接发生异常: channelId={}, userId={}, error={}",
                 channelId, userId, cause.getMessage(), cause);

        try {
            // 清理连接资源
            connectionManager.removeConnection(channelId);
            connectionManager.broadcastAllOnlineUsers();
        } catch (Exception e) {
            log.error("清理异常连接时发生异常: channelId={}, error={}", channelId, e.getMessage(), e);
        }

        ctx.close();
    }

    /**
     * 用户事件触发（如心跳检测、握手完成）
     */
    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof HandshakeComplete) {
            // WebSocket握手完成，执行用户连接逻辑
            handleHandshakeComplete(ctx);
        } else if (evt instanceof IdleStateEvent event) {
            String channelId = ctx.channel().id().asShortText();
            Long userId = ctx.channel().attr(HandshakeAuthHandler.USER_ID_ATTR).get();

            if (event.state() == IdleState.READER_IDLE) {
                log.info("客户端读空闲超时，主动断开连接: channelId={}, userId={}", channelId, userId);

                // 获取ConnectionContext
                ConnectionContext connectionContext = connectionManager.getConnection(channelId);

                // 处理连接断开逻辑（移除连接、处理房间离开、广播在线用户）
                handleConnectionDisconnection(channelId, userId, connectionContext);

                // 关闭连接
                ctx.close();
            }
        } else {
            super.userEventTriggered(ctx, evt);
        }
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 处理WebSocket握手完成事件
     */
    private void handleHandshakeComplete(ChannelHandlerContext ctx) {
        String channelId = ctx.channel().id().asShortText();
        String remoteAddress = getRemoteAddress(ctx);
        log.info("WebSocket握手完成: channelId={}, remoteAddress={}", channelId, remoteAddress);

        // 从HandshakeAuthHandler设置的Channel属性中获取用户信息
        Long userId = ctx.channel().attr(HandshakeAuthHandler.USER_ID_ATTR).get();
        String username = ctx.channel().attr(HandshakeAuthHandler.USERNAME_ATTR).get();

        if (userId == null) {
            log.warn("无法获取用户ID，可能认证未通过: channelId={}", channelId);
            ctx.close();
            return;
        }

        // 验证用户有效性
        UserEntity user = validateUser(userId);
        if (user == null) {
            log.warn("无效的用户ID: userId={}, channelId={}", userId, channelId);
            sendErrorResponse(ctx, "无效的用户ID");
            ctx.close();
            return;
        }

        // 创建或更新Player对象
        Player player = createOrUpdatePlayer(userId, user);
        if (player == null) {
            log.error("创建Player对象失败: userId={}, channelId={}", userId, channelId);
            sendErrorResponse(ctx, "创建玩家对象失败");
            ctx.close();
            return;
        }

        // 创建ConnectionContext并管理连接
        ConnectionContext connectionContext = new NettyConnectionContext(ctx.channel());
        connectionContext.setUserId(userId);
        connectionManager.addConnection(channelId, connectionContext, player);

        // 发送欢迎消息
        sendWelcomeMessage(connectionContext, user);

        // 广播在线用户列表
        connectionManager.broadcastAllOnlineUsers();

        log.info("WebSocket连接成功建立: userId={}, username={}, channelId={}", userId, username, channelId);
    }

    /**
     * 处理连接断开的通用逻辑
     *
     * @param channelId 连接ID
     * @param userId 用户ID
     * @param connectionContext 连接上下文
     */
    private void handleConnectionDisconnection(String channelId, Long userId, ConnectionContext connectionContext) {
        try {
            if (connectionContext != null) {
                // 移除连接并处理玩家离开房间
                Long disconnectedUserId = connectionManager.removeConnection(channelId);

                if (disconnectedUserId != null) {
                    try {
                        roomService.leaveRoom(
                            WebSocketMsg.response("disconnect", ModuleType.ROOM, CmdType.ROOM_LEAVE, null),
                            connectionContext
                        );
                    } catch (Exception e) {
                        log.error("处理玩家离开房间时发生异常: userId={}, error={}", disconnectedUserId, e.getMessage(), e);
                    }
                    log.info("玩家断线: userId={}, 状态保留", disconnectedUserId);
                }
            }

            // 广播更新后的在线用户列表
            connectionManager.broadcastAllOnlineUsers();

        } catch (Exception e) {
            log.error("处理WebSocket连接关闭时发生异常: channelId={}, error={}", channelId, e.getMessage(), e);
        }
    }

    /**
     * 处理文本消息
     */
    private void handleTextMessage(ChannelHandlerContext ctx, TextWebSocketFrame frame, Long userId) {
        String channelId = ctx.channel().id().asShortText();
        String messageContent = frame.text();
        log.debug("收到WebSocket消息: userId={}, channelId={}, message={}", userId, channelId, messageContent);

        try {
            // 解析消息
            WebSocketMsg<?> msg;
            try {
                msg = objectMapper.readValue(messageContent, WebSocketMsg.class);
            } catch (Exception parseException) {
                log.warn("收到无法解析的消息，可能是未实现的功能: userId={}, channelId={}, message={}",
                        userId, channelId, messageContent);
                return;
            }

            // 获取ConnectionContext
            ConnectionContext connectionContext = connectionManager.getConnection(ctx.channel().id().asShortText());
            if (connectionContext == null) {
                log.warn("无法找到ConnectionContext，可能连接已断开: channelId={}", channelId);
                sendErrorResponse(ctx, "连接状态异常，请重新连接");
                return;
            }

            // 通过Dispatcher处理消息
            WebSocketMsg<?> response = dispatcher.dispatch(msg, connectionContext);
            if (response != null) {
                sendWebSocketMessage(ctx, response);
            }

        } catch (Exception e) {
            log.error("处理WebSocket消息时发生异常: userId={}, channelId={}, error={}",
                     userId, channelId, e.getMessage(), e);
            sendErrorResponse(ctx, "消息处理异常: " + e.getMessage());
        }
    }


    /**
     * 处理Pong帧
     */
    private void handlePongFrame(ChannelHandlerContext ctx, PongWebSocketFrame frame) {
        log.debug("收到Pong帧: channelId={}", ctx.channel().id().asShortText());
    }

    /**
     * 处理关闭帧
     */
    private void handleCloseFrame(ChannelHandlerContext ctx, CloseWebSocketFrame frame) {
        String channelId = ctx.channel().id().asShortText();
        log.info("收到关闭帧: channelId={}, statusCode={}, reasonText={}",
                channelId, frame.statusCode(), frame.reasonText());

        // 响应关闭帧
        CloseWebSocketFrame closeFrame = new CloseWebSocketFrame(
            frame.statusCode(),
            frame.reasonText()
        );
        ctx.writeAndFlush(closeFrame).addListener(future -> ctx.close());
    }

    
    /**
     * 验证用户有效性
     */
    private UserEntity validateUser(Long userId) {
        if (userId == null) {
            return null;
        }

        try {
            return userMapper.selectById(userId);
        } catch (Exception e) {
            log.error("查询用户时发生异常: userId={}, error={}", userId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 创建或更新Player对象
     */
    private Player createOrUpdatePlayer(Long userId, UserEntity user) {
        try {
            Player player = connectionManager.getPlayerByUserId(userId);

            if (player == null) {
                // 首次连接
                player = new Player();
                player.setUserId(userId);
                player.setUsername(user.getUsername());
                player.setNickName(user.getName());
                player.enterLobby();
                log.info("创建新的Player对象: userId={}, username={}", userId, user.getUsername());
            } else {
                // 断线重连
                log.info("断线重连: userId={}, username={}, 原状态={}, 房间ID={}",
                        userId, user.getUsername(), player.getStatusDescription(), player.getRoomId());

                player.setUsername(user.getUsername());
                player.setNickName(user.getName());
                player.setOnline();
            }

            return player;
        } catch (Exception e) {
            log.error("创建或更新Player对象时发生异常: userId={}, error={}", userId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 发送欢迎消息
     */
    private void sendWelcomeMessage(ConnectionContext connectionContext, UserEntity user) {
        Map<String, Object> welcomeMessage = new HashMap<>();
        welcomeMessage.put("type", "welcome");
        welcomeMessage.put("message", "欢迎连接到游戏服务器！");
        welcomeMessage.put("user", Map.of(
            "id", user.getId(),
            "email", user.getEmail(),
            "username", user.getUsername(),
            "timestamp", LocalDateTime.now().toString()
        ));

        connectionContext.sendJsonMessageAsync(welcomeMessage);
    }

  
    /**
     * 发送WebSocket消息
     */
    private void sendWebSocketMessage(ChannelHandlerContext ctx, Object message) {
        try {
            String messageJson = objectMapper.writeValueAsString(message);
            ctx.writeAndFlush(new TextWebSocketFrame(messageJson));
        } catch (IOException e) {
            log.error("发送WebSocket消息失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 发送错误消息
     */
    private void sendErrorResponse(ChannelHandlerContext ctx, String errorMessage) {
        Map<String, Object> errorResponse = new HashMap<>();
        errorResponse.put("type", "error");
        errorResponse.put("message", errorMessage);
        errorResponse.put("timestamp", LocalDateTime.now().toString());

        sendWebSocketMessage(ctx, errorResponse);
    }

    /**
     * 获取远程地址
     */
    private String getRemoteAddress(ChannelHandlerContext ctx) {
        InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
        return remoteAddress != null ? remoteAddress.getAddress().getHostAddress() : "unknown";
    }
}