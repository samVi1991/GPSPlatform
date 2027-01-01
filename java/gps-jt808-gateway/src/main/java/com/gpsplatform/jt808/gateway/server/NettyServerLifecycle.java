package com.gpsplatform.jt808.gateway.server;

import com.gpsplatform.jt808.gateway.JT808Properties;
import io.netty.channel.ChannelFuture;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.util.concurrent.DefaultThreadFactory;
import io.netty.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

/** 把一个 Netty 服务接入 Spring 的启动和停止流程。端口绑定失败时启动失败。 */
abstract class NettyServerLifecycle implements SmartLifecycle {

    private final Logger log = LoggerFactory.getLogger(getClass());
    private final String name;
    private final int port;
    private final JT808Properties properties;

    private EventLoopGroup acceptors;
    private EventLoopGroup workers;
    private volatile boolean running;

    NettyServerLifecycle(String name, int port, JT808Properties properties) {
        this.name = name;
        this.port = port;
        this.properties = properties;
    }

    abstract ChannelFuture bind(EventLoopGroup acceptors, EventLoopGroup workers, int port);

    @Override
    public void start() {
        acceptors = new NioEventLoopGroup(1, new DefaultThreadFactory(name + "-accept"));
        workers = new NioEventLoopGroup(properties.eventLoopCount(), new DefaultThreadFactory(name));
        ChannelFuture bound = bind(acceptors, workers, port).awaitUninterruptibly();
        if (!bound.isSuccess()) {
            shutdown();
            throw new IllegalStateException("%s 无法监听端口 %d".formatted(name, port), bound.cause());
        }
        running = true;
        log.info("{} 已启动，端口 {}", name, port);
    }

    @Override
    public void stop() {
        running = false;
        shutdown();
        log.info("{} 已停止", name);
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void shutdown() {
        Future<?> acceptorsStopped = shutdown(acceptors);
        Future<?> workersStopped = shutdown(workers);
        acceptorsStopped.awaitUninterruptibly();
        workersStopped.awaitUninterruptibly();
    }

    private Future<?> shutdown(EventLoopGroup group) {
        return group.shutdownGracefully(properties.quietPeriodSeconds(), properties.shutdownTimeoutSeconds(),
                TimeUnit.SECONDS);
    }
}
