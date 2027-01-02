package com.gpsplatform.jt808.gateway.server;

import com.gpsplatform.dispatcher.SourcePackageDispatcher;
import com.gpsplatform.jt808.gateway.JT808Properties;
import com.gpsplatform.jt808.gateway.message.JT808MessageHandler;
import com.gpsplatform.jt808.gateway.message.TransmitAddressFilter;
import com.gpsplatform.jt808.gateway.metrics.GatewayMetrics;
import com.gpsplatform.jt808.gateway.session.TcpSessionManager;
import com.gpsplatform.jt808.protocol.JT808FrameDecoder;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.timeout.IdleStateHandler;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component
public class TcpServer extends NettyServerLifecycle {

    private final JT808Properties properties;
    private final TcpServerHandler handler;

    public TcpServer(JT808Properties properties, JT808MessageHandler messageHandler, TcpSessionManager sessions,
            TransmitAddressFilter transmitFilter, SourcePackageDispatcher dispatcher,
            @Qualifier("tcpMetrics") GatewayMetrics metrics) {
        super("jt808-tcp", properties.tcpPort(), properties);
        this.properties = properties;
        handler = new TcpServerHandler(messageHandler, sessions, transmitFilter, dispatcher, metrics);
    }

    @Override
    ChannelFuture bind(EventLoopGroup acceptors, EventLoopGroup workers, int port) {
        return new ServerBootstrap()
                .group(acceptors, workers)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, properties.soBacklog())
                .option(ChannelOption.SO_REUSEADDR, true)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childHandler(new ChannelInitializer<Channel>() {
                    @Override
                    protected void initChannel(Channel channel) {
                        channel.pipeline().addLast(
                                new IdleStateHandler(properties.readerIdleTimeSeconds(),
                                        properties.writerIdleTimeSeconds(), properties.allIdleTimeSeconds()),
                                new JT808FrameDecoder(properties.maxFrameLength()),
                                handler);
                    }
                })
                .bind(port);
    }
}
