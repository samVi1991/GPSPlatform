package com.gpsplatform.jt808.protocol;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.DelimiterBasedFrameDecoder;

/** 按 0x7E 切分 TCP 字节流，输出补回首尾标识位的 {@code byte[]}。 */
public class JT808FrameDecoder extends DelimiterBasedFrameDecoder {

    public JT808FrameDecoder(int maxFrameLength) {
        super(maxFrameLength, Unpooled.wrappedBuffer(new byte[] {JT808Codec.FLAG}));
    }

    @Override
    protected Object decode(ChannelHandlerContext ctx, ByteBuf buffer) throws Exception {
        ByteBuf content = (ByteBuf) super.decode(ctx, buffer);
        if (content == null) {
            return null;
        }
        try {
            int length = content.readableBytes();
            if (length == 0) {
                // 相邻报文的尾标识与首标识之间是空帧。
                return null;
            }
            byte[] frame = new byte[length + 2];
            frame[0] = JT808Codec.FLAG;
            content.readBytes(frame, 1, length);
            frame[length + 1] = JT808Codec.FLAG;
            return frame;
        } finally {
            content.release();
        }
    }
}
