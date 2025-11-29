package com.lb.net.netty;

import com.lb.Auth.JwtHelper;
import com.lb.net.netty.handler.NettyWebSocketServerHandler;
import com.lb.net.netty.auth.HandshakeAuthHandler;
import com.lb.mapper.UserMapper;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.TimeUnit;

/**
 * Netty WebSocket服务器
 * 负责启动和管理Netty WebSocket服务器
 *
 * @author LiarBar
 * @version 1.0
 */
@Slf4j
@Component
public class NettyWebSocketServer {

    @Value("${netty.websocket.port:8090}")
    private int port;

    @Value("${netty.websocket.path:/websocket}")
    private String websocketPath;

    @Value("${netty.websocket.boss-threads:1}")
    private int bossThreads;

    @Value("${netty.websocket.worker-threads:0}")
    private int workerThreads;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel serverChannel;

    @Autowired
    private JwtHelper jwtHelper;

    @Autowired
    private NettyWebSocketServerHandler webSocketServerHandler;

    @Autowired
    private UserMapper userMapper;

    /**
     * 启动Netty WebSocket服务器
     */
    @PostConstruct
    public void start() {
        log.info("正在启动Netty WebSocket服务器，端口: {}, 路径: {}", port, websocketPath);

        // 创建线程组
        bossGroup = new NioEventLoopGroup(bossThreads);
        workerGroup = new NioEventLoopGroup(workerThreads);

        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .handler(new LoggingHandler(LogLevel.INFO))
                    .childHandler(new ChannelInitializer<SocketChannel>() {
                        @Override
                        protected void initChannel(SocketChannel ch) throws Exception {
                            ChannelPipeline pipeline = ch.pipeline();

                            // HTTP编解码器
                            pipeline.addLast(new HttpServerCodec());

                            // HTTP对象聚合器，将多个消息转换为单一的FullHttpRequest
                            pipeline.addLast(new HttpObjectAggregator(65536));

                            // 握手认证处理器（只在握手阶段执行，完成后自动移除）
                            pipeline.addLast(new HandshakeAuthHandler(jwtHelper, userMapper));

                            // 心跳检测：读空闲90秒，写空闲90秒，读写空闲120秒
                            pipeline.addLast(new IdleStateHandler(60*5, 0, 10, TimeUnit.SECONDS));

                            // WebSocket协议处理器（处理WebSocket帧转换）
                            pipeline.addLast(new WebSocketServerProtocolHandler(websocketPath, null, true, 65536));

                            // 自定义WebSocket处理器（使用Spring注入的共享实例）
                            pipeline.addLast(webSocketServerHandler);
                        }
                    })
                    .option(ChannelOption.SO_BACKLOG, 128)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    .childOption(ChannelOption.SO_RCVBUF, 32 * 1024)
                    .childOption(ChannelOption.SO_SNDBUF, 32 * 1024);

            // 绑定端口并启动服务器
            ChannelFuture future = bootstrap.bind(port).sync();
            serverChannel = future.channel();

            log.info("Netty WebSocket服务器启动成功！监听端口: {}, WebSocket路径: ws://localhost:{}{}",
                    port, port, websocketPath);

        } catch (InterruptedException e) {
            log.error("Netty WebSocket服务器启动被中断", e);
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("Netty WebSocket服务器启动失败", e);
            stop();
        }
    }

    /**
     * 停止Netty WebSocket服务器
     */
    @PreDestroy
    public void stop() {
        log.info("正在关闭Netty WebSocket服务器...");

        if (serverChannel != null && serverChannel.isOpen()) {
            serverChannel.close().awaitUninterruptibly();
        }

        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }

        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
        }

        log.info("Netty WebSocket服务器已关闭");
    }

    /**
     * 获取服务器状态
     * @return true-服务器运行中，false-服务器已关闭
     */
    public boolean isRunning() {
        return serverChannel != null && serverChannel.isOpen();
    }
}