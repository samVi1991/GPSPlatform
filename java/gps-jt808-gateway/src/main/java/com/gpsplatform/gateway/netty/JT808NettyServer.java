package com.gpsplatform.gateway.netty;

import com.gpsplatform.gateway.protocol.JT808Codec;
import com.gpsplatform.pubsub.JT808Producer;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.DelimiterBasedFrameDecoder;
import io.netty.handler.timeout.IdleStateHandler;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
public class JT808NettyServer {

    private static final Logger log = LoggerFactory.getLogger(JT808NettyServer.class);

    @Value("${jt808.tcp.port:13008}")
    private int tcpPort;

    @Value("${jt808.tcp.idle-seconds:180}")
    private int idleSeconds;

    @Value("${jt808.tcp.enabled:true}")
    private boolean enabled;

    private final JT808Producer producer;
    private final ConcurrentHashMap<String, ChannelHandlerContext> sessions = new ConcurrentHashMap<>();
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel serverChannel;

    public JT808NettyServer(@Autowired(required = false) JT808Producer producer) {
        this.producer = producer;
    }

    @PostConstruct
    public void start() throws InterruptedException {
        if (!enabled) {
            return;
        }
        bossGroup = new NioEventLoopGroup(1);
        workerGroup = new NioEventLoopGroup();
        ServerBootstrap bootstrap = new ServerBootstrap()
                .group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                        ch.pipeline().addLast(
                                new IdleStateHandler(idleSeconds, 0, 0, TimeUnit.SECONDS),
                                new DelimiterBasedFrameDecoder(2048, Unpooled.copiedBuffer(new byte[]{JT808Codec.DELIMITER})),
                                new JT808TcpChannelHandler(producer, sessions)
                        );
                    }
                })
                .option(ChannelOption.SO_BACKLOG, 1024)
                .childOption(ChannelOption.SO_KEEPALIVE, true);

        serverChannel = bootstrap.bind(tcpPort).sync().channel();
        log.info("JT808 Netty TCP Gateway started on port {}", tcpPort);
    }

    @PreDestroy
    public void stop() {
        if (serverChannel != null) {
            serverChannel.close();
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
        }
        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }
    }
}
