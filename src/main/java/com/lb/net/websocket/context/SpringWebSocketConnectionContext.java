package com.lb.net.websocket.context;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lb.net.ConnectionContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spring WebSocket的ConnectionContext实现
 * 封装WebSocketSession，提供统一的连接上下文接口
 *
 * @version 1.0
 */
@Slf4j
public class SpringWebSocketConnectionContext implements ConnectionContext {

    private final WebSocketSession session;
    private final Map<String, Object> attributes = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final long connectTime;

    // 统计信息
    private long sentMessageCount = 0;
    private long receivedMessageCount = 0;
    private volatile long lastActiveTime;

    /**
     * 构造函数
     * @param session Spring WebSocket会话
     */
    public SpringWebSocketConnectionContext(WebSocketSession session) {
        this.session = session;
        this.connectTime = System.currentTimeMillis();
        this.lastActiveTime = this.connectTime;

        // 将WebSocketSession的属性复制到本地attributes
        if (session.getAttributes() != null) {
            this.attributes.putAll(session.getAttributes());
        }
    }

    @Override
    public String getId() {
        return session.getId();
    }

    @Override
    public Long getUserId() {
        Object userId = getAttribute("userId");
        if (userId instanceof Long) {
            return (Long) userId;
        }
        if (userId instanceof String) {
            try {
                return Long.parseLong((String) userId);
            } catch (NumberFormatException e) {
                log.warn("userId不是有效数字: {}", userId);
            }
        }
        return null;
    }

    @Override
    public void setUserId(Long userId) {
        setAttribute("userId", userId);
    }

    @Override
    public boolean isOpen() {
        return session != null && session.isOpen();
    }

    @Override
    public long getConnectTime() {
        return connectTime;
    }

    @Override
    public long getLastActiveTime() {
        return lastActiveTime;
    }

    
    @Override
    public boolean sendMessage(String message) {
        if (!isOpen()) {
            log.warn("尝试向非活跃连接发送消息: connectionId={}", getId());
            return false;
        }

        try {
            session.sendMessage(new TextMessage(message));
            incrementSentMessageCount();
            return true;
        } catch (IOException e) {
            log.error("发送消息失败: connectionId={}, error={}", getId(), e.getMessage());
            return false;
        }
    }

    @Override
    public boolean sendJsonMessage(Object object) {
        try {
            String jsonMessage = objectMapper.writeValueAsString(object);
            return sendMessage(jsonMessage);
        } catch (Exception e) {
            log.error("序列化JSON消息失败: connectionId={}, error={}", getId(), e.getMessage());
            return false;
        }
    }

    @Override
    public void sendMessageAsync(String message) {
        CompletableFuture.runAsync(() -> sendMessage(message))
            .exceptionally(throwable -> {
                log.error("异步发送消息失败: connectionId={}, error={}",
                    getId(), throwable.getMessage());
                return null;
            });
    }

    @Override
    public void sendJsonMessageAsync(Object object) {
        CompletableFuture.runAsync(() -> sendJsonMessage(object))
            .exceptionally(throwable -> {
                log.error("异步发送JSON消息失败: connectionId={}, error={}",
                    getId(), throwable.getMessage());
                return null;
            });
    }

    @Override
    public void setAttribute(String key, Object value) {
        attributes.put(key, value);
    }

    @Override
    public Object getAttribute(String key) {
        return attributes.get(key);
    }

    @Override
    public <T> T getAttribute(String key, Class<T> clazz) {
        Object value = attributes.get(key);
        if (value != null && clazz.isInstance(value)) {
            return clazz.cast(value);
        }
        return null;
    }

    @Override
    public Object removeAttribute(String key) {
        return attributes.remove(key);
    }

    @Override
    public Map<String, Object> getAttributes() {
        return new ConcurrentHashMap<>(attributes);
    }

    @Override
    public void close() {
        close("连接关闭");
    }

    @Override
    public void close(String reason) {
        if (session != null && session.isOpen()) {
            try {
                session.close();
                log.info("连接已关闭: connectionId={}, reason={}", getId(), reason);
            } catch (IOException e) {
                log.error("关闭连接失败: connectionId={}, error={}", getId(), e.getMessage());
            }
        }
    }

    @Override
    public String getRemoteAddress() {
        if (session != null && session.getRemoteAddress() != null) {
            return session.getRemoteAddress().getAddress().getHostAddress();
        }
        return "unknown";
    }

    @Override
    public String getUserAgent() {
        Object userAgent = getAttribute("userAgent");
        return userAgent != null ? userAgent.toString() : "unknown";
    }

    @Override
    public long getSentMessageCount() {
        return sentMessageCount;
    }

    @Override
    public long getReceivedMessageCount() {
        return receivedMessageCount;
    }

    @Override
    public void incrementSentMessageCount() {
        this.sentMessageCount++;
    }

    @Override
    public void incrementReceivedMessageCount() {
        this.receivedMessageCount++;
    }

    /**
     * 获取原始的WebSocketSession（用于兼容性）
     * @return WebSocketSession实例
     */
    public WebSocketSession getOriginalSession() {
        return session;
    }
}