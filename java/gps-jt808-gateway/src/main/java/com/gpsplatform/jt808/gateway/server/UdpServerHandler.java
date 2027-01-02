package com.gpsplatform.jt808.gateway.server;

import com.gpsplatform.dispatcher.SourcePackageDispatcher;
import com.gpsplatform.jt808.gateway.message.JT808MessageHandler;
import com.gpsplatform.jt808.gateway.metrics.GatewayMetrics;
import com.gpsplatform.jt808.gateway.session.UdpSessionManager;
import com.gpsplatform.jt808.protocol.JT808Codec;
import com.gpsplatform.jt808.protocol.JT808Exception;
import com.gpsplatform.jt808.protocol.JT808Message;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.socket.DatagramPacket;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class UdpServerHandler extends SimpleChannelInboundHandler<DatagramPacket> {

    private static final Logger log = LoggerFactory.getLogger(UdpServerHandler.class);

    private final JT808MessageHandler messageHandler;
    private final UdpSessionManager sessions;
    private final SourcePackageDispatcher dispatcher;
    private final GatewayMetrics metrics;

    UdpServerHandler(JT808MessageHandler messageHandler, UdpSessionManager sessions,
            SourcePackageDispatcher dispatcher, GatewayMetrics metrics) {
        this.messageHandler = messageHandler;
        this.sessions = sessions;
        this.dispatcher = dispatcher;
        this.metrics = metrics;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, DatagramPacket packet) {
        if (!packet.content().isReadable()) {
            return;
        }
        byte[] frame = ByteBufUtil.getBytes(packet.content());
        try {
            dispatcher.send(frame);
            metrics.received(frame.length);
            JT808Message message = JT808Codec.decode(frame);
            metrics.success();
            sessions.addOrUpdate(message.header().terminalPhoneNo(), ctx.channel(), packet.sender());
            byte[] reply = messageHandler.handle(message);
            if (reply != null) {
                metrics.sent(reply.length);
                ctx.writeAndFlush(new DatagramPacket(Unpooled.wrappedBuffer(reply), packet.sender()));
            }
        } catch (JT808Exception e) {
            metrics.fail();
            log.error("无效报文 {} {}: {}", packet.sender(), e.getMessage(), HexFormat.of().formatHex(frame));
        } catch (RuntimeException e) {
            metrics.fail();
            log.error("处理报文失败 {}: {}", packet.sender(), HexFormat.of().formatHex(frame), e);
        }
    }

    /** 所有终端共用这个 channel，出错时不能关闭它。 */
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("UDP 通道异常", cause);
    }
}
