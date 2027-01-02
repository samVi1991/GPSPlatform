package com.gpsplatform.jt808.gateway.server;

import com.gpsplatform.jt808.gateway.JT808Properties;
import com.gpsplatform.jt808.gateway.webapi.WebApiRoutes;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import org.springframework.stereotype.Component;

@Component
public class WebApiServer extends NettyServerLifecycle {

    private static final int MAX_CONTENT_LENGTH = 65_536;

    private final JT808Properties properties;
    private final WebApiServerHandler handler;

    public WebApiServer(JT808Properties properties, WebApiRoutes routes) {
        super("jt808-webapi", properties.webApiPort(), properties);
        this.properties = properties;
        handler = new WebApiServerHandler(routes);
    }

    @Override
    ChannelFuture bind(EventLoopGroup acceptors, EventLoopGroup workers, int port) {
        return new ServerBootstrap()
                .group(acceptors, workers)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, properties.soBacklog())
                .option(ChannelOption.SO_REUSEADDR, true)
                .childHandler(new ChannelInitializer<Channel>() {
                    @Override
                    protected void initChannel(Channel channel) {
                        channel.pipeline().addLast(
                                new HttpServerCodec(), new HttpObjectAggregator(MAX_CONTENT_LENGTH), handler);
                    }
                })
                .bind(port);
    }
}
