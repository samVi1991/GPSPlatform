package com.gpsplatform.jt808.gateway.server;

import com.gpsplatform.dispatcher.SourcePackageDispatcher;
import com.gpsplatform.jt808.gateway.JT808Properties;
import com.gpsplatform.jt808.gateway.message.JT808MessageHandler;
import com.gpsplatform.jt808.gateway.metrics.GatewayMetrics;
import com.gpsplatform.jt808.gateway.session.UdpSessionManager;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.FixedRecvByteBufAllocator;
import io.netty.channel.socket.nio.NioDatagramChannel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

@Component
public class UdpServer extends NettyServerLifecycle {

    /** UDP 数据报的最大长度。Netty 默认只接收 2048 字节，超出部分会被截断。 */
    private static final int MAX_DATAGRAM_LENGTH = 65_535;

    private final UdpServerHandler handler;

    public UdpServer(JT808Properties properties, JT808MessageHandler messageHandler, UdpSessionManager sessions,
            SourcePackageDispatcher dispatcher, @Qualifier("udpMetrics") GatewayMetrics metrics) {
        super("jt808-udp", properties.udpPort(), properties);
        handler = new UdpServerHandler(messageHandler, sessions, dispatcher, metrics);
    }

    @Override
    ChannelFuture bind(EventLoopGroup acceptors, EventLoopGroup workers, int port) {
        return new Bootstrap()
                .group(workers)
                .channel(NioDatagramChannel.class)
                .option(ChannelOption.RCVBUF_ALLOCATOR, new FixedRecvByteBufAllocator(MAX_DATAGRAM_LENGTH))
                .handler(handler)
                .bind(port);
    }
}
