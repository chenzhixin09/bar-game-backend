package com.lb.config;

import com.lb.websocket.GlobalSocketEndpoint;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * WebSocket配置类
 * 配置Spring WebSocket支持和握手拦截器来获取Spring Security上下文
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    @Autowired
    private GlobalSocketEndpoint globalSocketEndpoint;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(globalSocketEndpoint, "/ws")
                .addInterceptors(new WebSocketHandshakeInterceptor())
                .setAllowedOrigins("*");
    }

    /**
     * WebSocket握手拦截器
     * 在握手时获取Spring Security上下文中的用户信息并传递给WebSocket会话
     */
    public static class WebSocketHandshakeInterceptor implements HandshakeInterceptor {

        @Override
        public boolean beforeHandshake(ServerHttpRequest request,
                                     ServerHttpResponse response,
                                     WebSocketHandler wsHandler,
                                     Map<String, Object> attributes) throws Exception {

            // 从Spring Security上下文获取已认证的用户信息
            SecurityContext securityContext = SecurityContextHolder.getContext();

            if (securityContext != null && securityContext.getAuthentication() != null) {
                String username = securityContext.getAuthentication().getName();

                // 将用户信息传递给WebSocket会话属性
                attributes.put("userId", username);
                attributes.put("authentication", securityContext.getAuthentication());

                System.out.println("WebSocket握手成功，用户: " + username);
                return true;
            }

            // 如果没有认证信息，拒绝握手
            System.out.println("WebSocket握手失败：用户未认证");
            return false;
        }

        @Override
        public void afterHandshake(ServerHttpRequest request,
                                 ServerHttpResponse response,
                                 WebSocketHandler wsHandler,
                                 Exception exception) {
            // 握手后处理，这里不需要特殊处理
        }
    }
}