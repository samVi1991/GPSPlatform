package com.gpsplatform.jt808.nettyserver;

import com.gpsplatform.jt808.protocol.JT808FrameDecoder;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.timeout.IdleStateHandler;
import io.netty.util.concurrent.DefaultThreadFactory;
import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

@Component
public class JT808NettyServer implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(JT808NettyServer.class);
    private static final int SO_BACKLOG = 8192;

    private final NettyOptions options;
    private final JT808ServerHandler handler;

    private EventLoopGroup acceptors;
    private EventLoopGroup workers;
    private volatile Channel channel;

    JT808NettyServer(NettyOptions options, JT808ServerHandler handler) {
        this.options = options;
        this.handler = handler;
    }

    @Override
    public void start() {
        acceptors = new NioEventLoopGroup(1, new DefaultThreadFactory("jt808-accept"));
        workers = new NioEventLoopGroup(0, new DefaultThreadFactory("jt808"));
        ServerBootstrap bootstrap = new ServerBootstrap()
                .group(acceptors, workers)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, SO_BACKLOG)
                .option(ChannelOption.SO_REUSEADDR, true)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childHandler(new ChannelInitializer<Channel>() {
                    @Override
                    protected void initChannel(Channel child) {
                        child.pipeline().addLast(
                                new IdleStateHandler(options.readerIdleTimeSeconds(),
                                        options.writerIdleTimeSeconds(), options.allIdleTimeSeconds()),
                                new JT808FrameDecoder(options.maxFrameLength()),
                                handler);
                    }
                });
        InetSocketAddress address = options.host().isEmpty()
                ? new InetSocketAddress(options.port()) : new InetSocketAddress(options.host(), options.port());
        ChannelFuture bound = bootstrap.bind(address).awaitUninterruptibly();
        if (!bound.isSuccess()) {
            shutdown();
            throw new IllegalStateException("无法监听 " + address, bound.cause());
        }
        channel = bound.channel();
        log.info("已启动，监听 {}", channel.localAddress());
    }

    int port() {
        return ((InetSocketAddress) channel.localAddress()).getPort();
    }

    @Override
    public void stop() {
        channel = null;
        shutdown();
    }

    @Override
    public boolean isRunning() {
        return channel != null;
    }

    private void shutdown() {
        acceptors.shutdownGracefully(100, 1_000, TimeUnit.MILLISECONDS);
        workers.shutdownGracefully(100, 1_000, TimeUnit.MILLISECONDS).awaitUninterruptibly();
    }
}
