package com.lb.config;

import com.lb.Auth.JwtHelper;
import com.lb.entity.UserEntity;
import com.lb.mapper.UserMapper;
import com.lb.websocket.GlobalSocketEndpoint;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.URI;
import java.util.Map;

/**
 * WebSocket配置类
 * 配置Spring WebSocket支持和握手拦截器来从query参数获取token并验证用户身份
 */
@Slf4j
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    @Autowired
    private GlobalSocketEndpoint globalSocketEndpoint;

    @Autowired
    private JwtHelper jwtHelper;

    @Autowired
    private UserMapper userMapper;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(globalSocketEndpoint, "/ws")
                .addInterceptors(new WebSocketHandshakeInterceptor())
                .setAllowedOrigins("*");
    }

    /**
     * WebSocket握手拦截器
     * 在握手时从query参数中获取token并验证用户身份，然后传递给WebSocket会话
     */
    public class WebSocketHandshakeInterceptor implements HandshakeInterceptor {

        @Override
        public boolean beforeHandshake(ServerHttpRequest request,
                                     ServerHttpResponse response,
                                     WebSocketHandler wsHandler,
                                     Map<String, Object> attributes) throws Exception {

            try {
                // 从请求URI中获取query参数
                URI uri = request.getURI();
                String query = uri.getQuery();

                if (query == null || query.trim().isEmpty()) {
                    System.out.println("WebSocket握手失败：缺少token参数");
                    return false;
                }

                // 解析query参数，获取token
                String token = null;
                String[] queryParams = query.split("&");
                for (String param : queryParams) {
                    String[] keyValue = param.split("=");
                    if (keyValue.length == 2 && "token".equals(keyValue[0])) {
                        token = keyValue[1];
                        break;
                    }
                }

                if (token == null || token.trim().isEmpty()) {
                    log.warn("WebSocket握手失败：token参数为空");
                    return false;
                }

                // 验证token并获取用户名
                String username;
                try {
                    username = jwtHelper.getUsernameFromToken(token);
                } catch (io.jsonwebtoken.ExpiredJwtException e) {
                    log.warn("WebSocket握手失败：Token已过期，用户需要重新登录");
                    return false;
                } catch (io.jsonwebtoken.MalformedJwtException e) {
                    log.warn("WebSocket握手失败：Token格式错误");
                    return false;
                } catch (io.jsonwebtoken.SignatureException e) {
                    log.warn("WebSocket握手失败：Token签名验证失败");
                    return false;
                } catch (Exception e) {
                    log.warn("WebSocket握手失败：Token验证异常，{}", e.getMessage());
                    return false;
                }

                if (username == null || username.trim().isEmpty()) {
                    log.warn("WebSocket握手失败：无法从token中解析用户名");
                    return false;
                }

                // 根据用户名查询用户信息
                UserEntity user = userMapper.findByEmail(username);
                if (user == null) {
                    log.warn("WebSocket握手失败：用户不存在，用户名: {}", username);
                    return false;
                }

                // 将用户信息传递给WebSocket会话属性
                attributes.put("userId", user.getId());
                attributes.put("username", username);
                attributes.put("token", token);

                log.info("WebSocket握手成功，用户ID: {}, 用户名: {}", user.getId(), username);
                return true;

            } catch (Exception e) {
                log.warn("WebSocket握手异常，原因: {}", e.getMessage());
                // 不再打印完整的异常堆栈，避免日志污染
                return false;
            }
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