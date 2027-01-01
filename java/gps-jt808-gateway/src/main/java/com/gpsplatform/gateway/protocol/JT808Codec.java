package com.gpsplatform.gateway.protocol;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/**
 * JT/T 808-2013 framing, escaping, BCC checksum, and header codec.
 */
public final class JT808Codec {

    public static final byte DELIMITER = 0x7E;
    public static final byte ESCAPE = 0x7D;

    private JT808Codec() {}

    public record JT808Header(
            int msgId,
            int bodyProps,
            String terminalPhone,
            int msgSerialNo,
            boolean subPackage
    ) {}

    public record JT808Packet(
            JT808Header header,
            byte[] body,
            byte[] rawFrame
    ) {}

    public static byte[] unescape(byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
        for (int i = 0; i < data.length; i++) {
            if (data[i] == ESCAPE && i + 1 < data.length) {
                if (data[i + 1] == 0x02) {
                    out.write(DELIMITER);
                    i++;
                } else if (data[i + 1] == 0x01) {
                    out.write(ESCAPE);
                    i++;
                } else {
                    out.write(data[i]);
                }
            } else {
                out.write(data[i]);
            }
        }
        return out.toByteArray();
    }

    public static byte[] escape(byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length + 8);
        for (byte b : data) {
            if (b == DELIMITER) {
                out.write(ESCAPE);
                out.write(0x02);
            } else if (b == ESCAPE) {
                out.write(ESCAPE);
                out.write(0x01);
            } else {
                out.write(b);
            }
        }
        return out.toByteArray();
    }

    public static byte bcc(byte[] data, int offset, int length) {
        byte cs = 0;
        for (int i = offset; i < offset + length; i++) {
            cs ^= data[i];
        }
        return cs;
    }

    public static String bcdToString(byte[] bytes, int offset, int length) {
        StringBuilder sb = new StringBuilder(length * 2);
        for (int i = offset; i < offset + length; i++) {
            int b = bytes[i] & 0xFF;
            sb.append((b >> 4) & 0x0F).append(b & 0x0F);
        }
        return sb.toString();
    }

    public static byte[] stringToBcd(String digits, int byteLength) {
        String padded = digits;
        while (padded.length() < byteLength * 2) {
            padded = "0" + padded;
        }
        byte[] out = new byte[byteLength];
        for (int i = 0; i < byteLength; i++) {
            int hi = Character.digit(padded.charAt(i * 2), 10);
            int lo = Character.digit(padded.charAt(i * 2 + 1), 10);
            out[i] = (byte) ((hi << 4) | lo);
        }
        return out;
    }

    /**
     * Decode a JT808 frame (with or without leading/trailing 0x7E delimiters).
     */
    public static JT808Packet decode(byte[] frame) {
        int start = 0;
        int end = frame.length;
        if (end > 0 && frame[0] == DELIMITER) {
            start++;
        }
        if (end > start && frame[end - 1] == DELIMITER) {
            end--;
        }
        byte[] payload = unescape(Arrays.copyOfRange(frame, start, end));
        if (payload.length < 13) {
            throw new IllegalArgumentException("JT808 frame too short: " + payload.length);
        }
        byte expectedChecksum = payload[payload.length - 1];
        byte actualChecksum = bcc(payload, 0, payload.length - 1);
        if (expectedChecksum != actualChecksum) {
            throw new IllegalArgumentException(String.format(
                    "JT808 BCC checksum mismatch: expected=0x%02X actual=0x%02X", expectedChecksum, actualChecksum));
        }

        int msgId = ((payload[0] & 0xFF) << 8) | (payload[1] & 0xFF);
        int bodyProps = ((payload[2] & 0xFF) << 8) | (payload[3] & 0xFF);
        boolean subPackage = ((bodyProps >> 13) & 0x01) == 1;
        String terminalPhone = bcdToString(payload, 4, 6);
        int msgSerialNo = ((payload[10] & 0xFF) << 8) | (payload[11] & 0xFF);
        int headerLen = subPackage ? 16 : 12;
        byte[] body = Arrays.copyOfRange(payload, headerLen, payload.length - 1);

        return new JT808Packet(
                new JT808Header(msgId, bodyProps, terminalPhone, msgSerialNo, subPackage),
                body,
                frame
        );
    }

    /**
     * Build a 0x8001 platform general response frame.
     */
    public static byte[] encodePlatformGeneralResponse(String terminalPhone, int platformSerialNo,
                                                       int replySerialNo, int replyMsgId, byte result) {
        byte[] body = new byte[5];
        body[0] = (byte) ((replySerialNo >> 8) & 0xFF);
        body[1] = (byte) (replySerialNo & 0xFF);
        body[2] = (byte) ((replyMsgId >> 8) & 0xFF);
        body[3] = (byte) (replyMsgId & 0xFF);
        body[4] = result;
        return encode(0x8001, terminalPhone, platformSerialNo, body);
    }

    public static byte[] encode(int msgId, String terminalPhone, int serialNo, byte[] body) {
        ByteArrayOutputStream raw = new ByteArrayOutputStream(12 + body.length + 1);
        raw.write((msgId >> 8) & 0xFF);
        raw.write(msgId & 0xFF);
        raw.write((body.length >> 8) & 0xFF);
        raw.write(body.length & 0xFF);
        byte[] bcdPhone = stringToBcd(terminalPhone, 6);
        raw.writeBytes(bcdPhone);
        raw.write((serialNo >> 8) & 0xFF);
        raw.write(serialNo & 0xFF);
        raw.writeBytes(body);
        byte[] withoutCs = raw.toByteArray();
        raw.write(bcc(withoutCs, 0, withoutCs.length));

        byte[] escaped = escape(raw.toByteArray());
        ByteArrayOutputStream framed = new ByteArrayOutputStream(escaped.length + 2);
        framed.write(DELIMITER);
        framed.writeBytes(escaped);
        framed.write(DELIMITER);
        return framed.toByteArray();
    }
}
