package com.gpsplatform.jt808.protocol;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 报文取自 C# 网关的实测收发记录，见 java/parity/baseline/gateway-csharp.json。 */
class JT808ProtocolTest {

    private static final String REGISTER =
            "7e0100002e013812345678000a00280032313132333435736d616c6c6368693132333435363738393061624944313233343501d4c1413132333435497e";
    private static final String HEARTBEAT_SERIAL_7E = "7e00020000013812345678007d024d7e";
    private static final String LOCATION =
            "7e02000026013812345678007d01000000010000000200ba7f0e07e4f11c0028003c00001810151010100104000000640202007d01ab7e";

    @Test
    void repliesMatchRecordedCSharpBytes() {
        JT808ReplyFactory replies = new JT808ReplyFactory();

        assertEquals("7e8100000f0138123456780001000a004a3133383132333435363738cc7e",
                hex(replies.registerReply(decode(REGISTER).header())));
        assertEquals("7e800100050138123456780002000b010200bf7e",
                hex(replies.generalReply(decode("7e0102000c013812345678000b4a31333831323334353637384d7e").header())));
        // 流水号 0x7E、0x7D 在应答里需要再次转义。
        assertEquals("7e800100050138123456780003007d02000200ca7e",
                hex(replies.generalReply(decode(HEARTBEAT_SERIAL_7E).header())));
        assertEquals("7e800100050138123456780004007d01020000ce7e",
                hex(replies.generalReply(decode(LOCATION).header())));
    }

    @Test
    void platformSerialWrapsAt16Bits() {
        JT808ReplyFactory replies = new JT808ReplyFactory();
        JT808Header request = decode(HEARTBEAT_SERIAL_7E).header();
        for (int i = 0; i < 0xFFFF; i++) {
            replies.generalReply(request);
        }
        assertEquals(0, JT808Codec.decode(replies.generalReply(request)).header().serialNo());
    }

    @Test
    void decodesHeaderBodyAndKeepsOriginal() {
        JT808Message message = decode(LOCATION);

        assertEquals(JT808MsgId.LOCATION_REPORT, message.header().msgId());
        assertEquals("13812345678", message.header().terminalPhoneNo());
        assertEquals(0x7D, message.header().serialNo());
        assertEquals(38, message.header().bodyLength());
        assertEquals(38, message.body().length);
        assertFalse(message.header().subPackage());
        assertEquals(LOCATION, hex(message.original()));
    }

    @Test
    void decodesSubPackageHeader() {
        JT808Message message = decode("7e080120030138123456780010000300020102030a7e");

        assertTrue(message.header().subPackage());
        assertEquals(3, message.header().packageCount());
        assertEquals(2, message.header().packageIndex());
        assertArrayEquals(new byte[] {1, 2, 3}, message.body());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "7e020000260138123456780014000000010000000200ba7f0e07e4f11c0028003c00001810151010100104000000640202007d013d7e",
        "7e7e", "7e01027e", "00020000013812345678007d024d", "7e00020000013812345678007d034d7e",
        "7e00020000013812345678007d7e"})
    void rejectsMalformedFrames(String frame) {
        assertThrows(JT808Exception.class, () -> decode(frame));
    }

    @Test
    void frameDecoderHandlesStickyAndPartialReads() {
        EmbeddedChannel channel = new EmbeddedChannel(new JT808FrameDecoder(4096));
        byte[] stream = HexFormat.of().parseHex(HEARTBEAT_SERIAL_7E + LOCATION);
        for (byte b : stream) {
            channel.writeInbound(Unpooled.wrappedBuffer(new byte[] {b}));
        }
        channel.writeInbound(Unpooled.wrappedBuffer(stream));

        for (int round = 0; round < 2; round++) {
            assertEquals(HEARTBEAT_SERIAL_7E, hex(channel.readInbound()));
            assertEquals(LOCATION, hex(channel.readInbound()));
        }
        assertNull(channel.readInbound());
        assertFalse(channel.finish());
    }

    private static JT808Message decode(String hex) {
        return JT808Codec.decode(HexFormat.of().parseHex(hex));
    }

    private static String hex(byte[] data) {
        return HexFormat.of().formatHex(data);
    }
}
