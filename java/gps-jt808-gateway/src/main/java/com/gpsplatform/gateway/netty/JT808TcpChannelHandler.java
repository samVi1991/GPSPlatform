package com.gpsplatform.gateway.netty;

import com.gpsplatform.gateway.protocol.JT808Codec;
import com.gpsplatform.pubsub.JT808Producer;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.IdleStateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class JT808TcpChannelHandler extends SimpleChannelInboundHandler<ByteBuf> {

    private static final Logger log = LoggerFactory.getLogger(JT808TcpChannelHandler.class);

    private final JT808Producer producer;
    private final ConcurrentHashMap<String, ChannelHandlerContext> sessions;
    private final AtomicInteger serialCounter = new AtomicInteger(1);

    public JT808TcpChannelHandler(JT808Producer producer,
                                  ConcurrentHashMap<String, ChannelHandlerContext> sessions) {
        this.producer = producer;
        this.sessions = sessions;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, ByteBuf msg) {
        if (!msg.isReadable()) {
            return;
        }
        byte[] bytes = new byte[msg.readableBytes()];
        msg.readBytes(bytes);

        JT808Codec.JT808Packet packet = JT808Codec.decode(bytes);
        String phone = packet.header().terminalPhone();
        String msgIdHex = String.format("0x%04X", packet.header().msgId());
        sessions.put(phone, ctx);

        log.debug("Received JT808 msgId={} terminal={} serial={}",
                msgIdHex, phone, packet.header().msgSerialNo());

        if (producer != null) {
            producer.produceAsync(msgIdHex, phone, bytes);
        }

        byte[] reply = JT808Codec.encodePlatformGeneralResponse(
                phone,
                serialCounter.getAndIncrement() & 0xFFFF,
                packet.header().msgSerialNo(),
                packet.header().msgId(),
                (byte) 0x00
        );
        ctx.writeAndFlush(Unpooled.wrappedBuffer(reply));
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            log.info("Closing idle JT808 channel: {}", ctx.channel().remoteAddress());
            ctx.close();
        } else {
            super.userEventTriggered(ctx, evt);
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.warn("JT808 channel error on {}: {}", ctx.channel().remoteAddress(), cause.getMessage());
        ctx.close();
    }
}
