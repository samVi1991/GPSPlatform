package com.gpsplatform.jt808.nettyserver;

import com.gpsplatform.dispatcher.SourcePackageDispatcher;
import com.gpsplatform.jt808.protocol.JT808Codec;
import com.gpsplatform.jt808.protocol.JT808Exception;
import com.gpsplatform.jt808.protocol.JT808Header;
import com.gpsplatform.jt808.protocol.JT808MsgId;
import com.gpsplatform.jt808.protocol.JT808ReplyFactory;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandler.Sharable;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.IdleStateEvent;
import java.net.InetSocketAddress;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
@Sharable
class JT808ServerHandler extends SimpleChannelInboundHandler<byte[]> {

    private static final Logger log = LoggerFactory.getLogger(JT808ServerHandler.class);
    private static final HexFormat HEX = HexFormat.of().withUpperCase();

    private final NettyOptions options;
    private final SessionManager sessions;
    private final SourcePackageDispatcher dispatcher;
    private final JT808ReplyFactory replies = new JT808ReplyFactory();

    JT808ServerHandler(NettyOptions options, SessionManager sessions, SourcePackageDispatcher dispatcher) {
        this.options = options;
        this.sessions = sessions;
        this.dispatcher = dispatcher;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        if (options.ipWhiteListDisabled()) {
            String ip = ((InetSocketAddress) ctx.channel().remoteAddress()).getAddress().getHostAddress();
            if (!options.ipWhiteList().contains(ip)) {
                log.info("{} 不在白名单内，断开", ip);
                ctx.close();
                return;
            }
        }
        ctx.fireChannelActive();
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, byte[] frame) {
        dispatcher.send(frame);
        try {
            byte[] reply = handle(ctx, JT808Codec.decode(frame).header());
            if (log.isDebugEnabled()) {
                log.debug("接收 {} 应答 {}", HEX.formatHex(frame), reply == null ? "无" : HEX.formatHex(reply));
            }
            if (reply != null) {
                ctx.write(Unpooled.wrappedBuffer(reply));
            }
        } catch (JT808Exception e) {
            log.error("无效报文 {} {}: {}", ctx.channel().remoteAddress(), e.getMessage(), HEX.formatHex(frame));
        } catch (RuntimeException e) {
            log.error("处理报文失败 {}: {}", ctx.channel().remoteAddress(), HEX.formatHex(frame), e);
        }
    }

    private byte[] handle(ChannelHandlerContext ctx, JT808Header header) {
        String phone = header.terminalPhoneNo();
        return switch (header.msgId()) {
            case JT808MsgId.TERMINAL_REGISTER -> replies.registerReply(header);
            case JT808MsgId.TERMINAL_AUTH -> {
                sessions.register(phone, ctx.channel());
                yield replies.generalReply(header);
            }
            case JT808MsgId.HEARTBEAT -> {
                sessions.heartbeat(phone);
                yield replies.generalReply(header);
            }
            case JT808MsgId.TERMINAL_LOGOUT -> {
                sessions.removeByPhone(phone);
                yield replies.generalReply(header);
            }
            case JT808MsgId.LOCATION_REPORT, JT808MsgId.LOCATION_BATCH_UPLOAD -> replies.generalReply(header);
            default -> null;
        };
    }

    @Override
    public void channelReadComplete(ChannelHandlerContext ctx) {
        ctx.flush();
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        sessions.removeByChannel(ctx.channel());
        ctx.fireChannelInactive();
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object event) {
        if (event instanceof IdleStateEvent idle) {
            log.info("{} {}，断开 {}", ctx.channel().id(), idle.state(), ctx.channel().remoteAddress());
            ctx.close();
        }
        ctx.fireUserEventTriggered(event);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("{} 连接异常", ctx.channel().id(), cause);
        ctx.close();
    }
}
