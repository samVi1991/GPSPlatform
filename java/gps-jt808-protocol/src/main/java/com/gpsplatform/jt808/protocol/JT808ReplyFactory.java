package com.gpsplatform.jt808.protocol;

import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.util.concurrent.atomic.AtomicInteger;

/** 生成平台应答。平台流水号在同一个实例内递增，TCP 与 UDP 共用一个实例。 */
public class JT808ReplyFactory {

    private static final Charset GBK = Charset.forName("GBK");
    private static final byte SUCCESS = 0;

    private final AtomicInteger serialNo = new AtomicInteger();

    /** 平台通用应答 0x8001，结果固定为成功。 */
    public byte[] generalReply(JT808Header request) {
        byte[] body = ByteBuffer.allocate(5)
                .putShort((short) request.serialNo())
                .putShort((short) request.msgId())
                .put(SUCCESS)
                .array();
        return encode(JT808MsgId.PLATFORM_GENERAL_REPLY, request, body);
    }

    /** 终端注册应答 0x8100，鉴权码为 "J" + 手机号。 */
    public byte[] registerReply(JT808Header request) {
        byte[] code = ("J" + request.terminalPhoneNo()).getBytes(GBK);
        byte[] body = ByteBuffer.allocate(3 + code.length)
                .putShort((short) request.serialNo())
                .put(SUCCESS)
                .put(code)
                .array();
        return encode(JT808MsgId.TERMINAL_REGISTER_REPLY, request, body);
    }

    private byte[] encode(int msgId, JT808Header request, byte[] body) {
        return JT808Codec.encode(msgId, request.terminalPhoneNo(), serialNo.incrementAndGet() & 0xFFFF, body);
    }
}
