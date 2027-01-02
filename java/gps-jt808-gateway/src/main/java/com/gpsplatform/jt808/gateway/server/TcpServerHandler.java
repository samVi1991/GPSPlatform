package com.gpsplatform.jt808.gateway.server;

import com.gpsplatform.dispatcher.SourcePackageDispatcher;
import com.gpsplatform.jt808.gateway.message.JT808MessageHandler;
import com.gpsplatform.jt808.gateway.message.TransmitAddressFilter;
import com.gpsplatform.jt808.gateway.metrics.GatewayMetrics;
import com.gpsplatform.jt808.gateway.session.TcpSessionManager;
import com.gpsplatform.jt808.protocol.JT808Codec;
import com.gpsplatform.jt808.protocol.JT808Exception;
import com.gpsplatform.jt808.protocol.JT808Message;
import com.gpsplatform.jt808.protocol.JT808MsgId;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandler.Sharable;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import java.net.InetSocketAddress;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Sharable
class TcpServerHandler extends SimpleChannelInboundHandler<byte[]> {

    private static final Logger log = LoggerFactory.getLogger(TcpServerHandler.class);

    private final JT808MessageHandler messageHandler;
    private final TcpSessionManager sessions;
    private final TransmitAddressFilter transmitFilter;
    private final SourcePackageDispatcher dispatcher;
    private final GatewayMetrics metrics;

    TcpServerHandler(JT808MessageHandler messageHandler, TcpSessionManager sessions,
            TransmitAddressFilter transmitFilter, SourcePackageDispatcher dispatcher, GatewayMetrics metrics) {
        this.messageHandler = messageHandler;
        this.sessions = sessions;
        this.transmitFilter = transmitFilter;
        this.dispatcher = dispatcher;
        this.metrics = metrics;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, byte[] frame) {
        try {
            dispatcher.send(frame);
            JT808Message message = JT808Codec.decode(frame);
            metrics.success();
            metrics.received(frame.length);
            String phone = message.header().terminalPhoneNo();
            sessions.addIfAbsent(phone, ctx.channel());
            if (message.header().msgId() == JT808MsgId.HEARTBEAT) {
                sessions.heartbeat(phone);
            }
            byte[] reply = messageHandler.handle(message);
            if (reply != null && !transmitFilter.contains((InetSocketAddress) ctx.channel().remoteAddress())) {
                metrics.sent(reply.length);
                ctx.write(Unpooled.wrappedBuffer(reply));
            }
        } catch (JT808Exception e) {
            metrics.fail();
            log.error("无效报文 {} {}: {}", ctx.channel().remoteAddress(), e.getMessage(), HexFormat.of().formatHex(frame));
        } catch (RuntimeException e) {
            metrics.fail();
            log.error("处理报文失败 {}: {}", ctx.channel().remoteAddress(), HexFormat.of().formatHex(frame), e);
        }
    }

    @Override
    public void channelReadComplete(ChannelHandlerContext ctx) {
        ctx.flush();
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        log.debug("<<<{} {} 连接", ctx.channel().id(), ctx.channel().remoteAddress());
        ctx.fireChannelActive();
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        log.debug(">>>{} 断开", ctx.channel().id());
        sessions.removeByChannel(ctx.channel());
        ctx.fireChannelInactive();
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object event) {
        if (event instanceof IdleStateEvent idle && idle.state() == IdleState.READER_IDLE) {
            log.info("{} 长时间没有数据，断开 {}", ctx.channel().id(), ctx.channel().remoteAddress());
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
