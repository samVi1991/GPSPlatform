package com.gpsplatform.dispatcher;

import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioSocketChannel;
import java.net.InetSocketAddress;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 通过 TCP 长连接把源包转发到多个远端。
 *
 * <p>连接失败或断开后按 2、4、8… 秒重连，间隔最长 {@link #MAX_RETRY_SECONDS} 秒。远端未连接或来不及接收时，
 * 发往它的报文直接丢弃，不影响其他远端，也不会让网关积压内存。
 */
public class TcpSourcePackageDispatcher implements SourcePackageDispatcher, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(TcpSourcePackageDispatcher.class);
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final long MAX_RETRY_SECONDS = 300;

    private final EventLoopGroup group = new NioEventLoopGroup(1);
    private final Bootstrap bootstrap;
    private final Map<String, Remote> remotes = new ConcurrentHashMap<>();

    public TcpSourcePackageDispatcher(Collection<String> servers) {
        bootstrap = new Bootstrap()
                .group(group)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.TCP_NODELAY, true)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MS)
                .handler(new ReplyLogger());
        updateServers(servers);
    }

    @Override
    public void send(byte[] data) {
        for (Remote remote : remotes.values()) {
            remote.send(data);
        }
    }

    /** 使远端列表与给定的 host:port 一致：新增的开始连接，去掉的断开，不变的保持原连接。 */
    public synchronized void updateServers(Collection<String> servers) {
        Map<String, InetSocketAddress> wanted = new LinkedHashMap<>();
        for (String server : servers) {
            try {
                wanted.put(server, parse(server));
            } catch (IllegalArgumentException e) {
                log.error("忽略无效的转发地址 {}", server, e);
            }
        }
        for (String server : Set.copyOf(remotes.keySet())) {
            if (!wanted.containsKey(server)) {
                remotes.remove(server).close();
            }
        }
        wanted.forEach((server, address) -> {
            if (!remotes.containsKey(server)) {
                Remote remote = new Remote(server, address);
                remotes.put(server, remote);
                remote.connect();
            }
        });
    }

    @Override
    public synchronized void close() {
        remotes.values().forEach(Remote::close);
        remotes.clear();
        group.shutdownGracefully(0, 3, TimeUnit.SECONDS).awaitUninterruptibly();
    }

    private static InetSocketAddress parse(String server) {
        int colon = server.lastIndexOf(':');
        if (colon <= 0) {
            throw new IllegalArgumentException("格式应为 host:port");
        }
        return InetSocketAddress.createUnresolved(server.substring(0, colon),
                Integer.parseInt(server.substring(colon + 1).trim()));
    }

    private final class Remote {

        private final String name;
        private final InetSocketAddress address;
        private volatile Channel channel;
        private volatile boolean closed;
        // 只在事件循环上修改。
        private int attempts;
        private long dropped;

        Remote(String name, InetSocketAddress address) {
            this.name = name;
            this.address = address;
        }

        void connect() {
            if (closed) {
                return;
            }
            bootstrap.connect(address).addListener((ChannelFuture future) -> {
                if (!future.isSuccess()) {
                    log.error("连接转发服务器 {} 失败: {}", name, future.cause().toString());
                    retry();
                    return;
                }
                attempts = 0;
                channel = future.channel();
                if (closed) {
                    channel.close();
                    return;
                }
                log.info("已连接转发服务器 {}", name);
                channel.closeFuture().addListener(f -> {
                    channel = null;
                    if (!closed) {
                        log.error("转发服务器 {} 断开", name);
                        retry();
                    }
                });
            });
        }

        void send(byte[] data) {
            Channel current = channel;
            if (current != null && current.isWritable()) {
                current.writeAndFlush(Unpooled.wrappedBuffer(data));
                return;
            }
            group.execute(() -> {
                if (++dropped % 1_000 == 1) {
                    log.error("转发服务器 {} 未连接或来不及接收，累计丢弃 {} 个源包", name, dropped);
                }
            });
        }

        void close() {
            closed = true;
            Channel current = channel;
            if (current != null) {
                current.close();
            }
        }

        private void retry() {
            if (closed || group.isShuttingDown()) {
                return;
            }
            attempts++;
            long delay = attempts >= 9 ? MAX_RETRY_SECONDS : Math.min(MAX_RETRY_SECONDS, 1L << attempts);
            log.info("{} 秒后第 {} 次重连转发服务器 {}", delay, attempts, name);
            group.schedule(this::connect, delay, TimeUnit.SECONDS);
        }
    }

    /** 远端的返回数据只记日志。 */
    @ChannelHandler.Sharable
    private static final class ReplyLogger extends SimpleChannelInboundHandler<io.netty.buffer.ByteBuf> {

        @Override
        protected void channelRead0(ChannelHandlerContext ctx, io.netty.buffer.ByteBuf message) {
            if (log.isDebugEnabled()) {
                log.debug("转发服务器 {} 返回 {}", ctx.channel().remoteAddress(), ByteBufUtil.hexDump(message));
            }
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            log.error("转发连接 {} 异常", ctx.channel().remoteAddress(), cause);
            ctx.close();
        }
    }
}
