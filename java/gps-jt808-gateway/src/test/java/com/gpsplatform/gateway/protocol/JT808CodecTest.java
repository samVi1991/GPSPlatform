package com.gpsplatform.gateway.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JT808CodecTest {

    @Test
    void testEncodeAndDecodeHeartbeatAndGeneralResponse() {
        byte[] heartbeat = JT808Codec.encode(0x0002, "013800138000", 42, new byte[0]);
        assertEquals(JT808Codec.DELIMITER, heartbeat[0]);
        assertEquals(JT808Codec.DELIMITER, heartbeat[heartbeat.length - 1]);

        JT808Codec.JT808Packet decoded = JT808Codec.decode(heartbeat);
        assertEquals(0x0002, decoded.header().msgId());
        assertEquals("013800138000", decoded.header().terminalPhone());
        assertEquals(42, decoded.header().msgSerialNo());
        assertEquals(0, decoded.body().length);

        byte[] reply = JT808Codec.encodePlatformGeneralResponse("013800138000", 1, 42, 0x0002, (byte) 0x00);
        JT808Codec.JT808Packet replyPacket = JT808Codec.decode(reply);
        assertEquals(0x8001, replyPacket.header().msgId());
        assertEquals(5, replyPacket.body().length);
    }

    @Test
    void testEscapeAndUnescapeSpecialBytes() {
        byte[] body = new byte[]{0x7E, 0x7D, 0x01, 0x02};
        byte[] frame = JT808Codec.encode(0x0200, "013800138001", 7, body);
        JT808Codec.JT808Packet decoded = JT808Codec.decode(frame);
        assertArrayEquals(body, decoded.body());
    }
}
