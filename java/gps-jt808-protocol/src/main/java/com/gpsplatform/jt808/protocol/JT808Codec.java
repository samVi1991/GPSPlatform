package com.gpsplatform.jt808.protocol;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HexFormat;

/** JT/T 808-2013 报文编解码：转义、异或校验、BCD 手机号。 */
public final class JT808Codec {

    public static final byte FLAG = 0x7E;

    private static final byte ESCAPE = 0x7D;
    private static final int HEADER_LENGTH = 12;
    private static final int SUB_PACKAGE_HEADER_LENGTH = 4;
    private static final int BODY_LENGTH_MASK = 0x03FF;
    private static final int ENCRYPTION_SHIFT = 10;
    private static final int SUB_PACKAGE_BIT = 0x2000;
    private static final int PHONE_BYTES = 6;

    private JT808Codec() {}

    /**
     * 解析一个含首尾 0x7E 的完整报文。
     *
     * @throws JT808Exception 长度、标识位、转义或校验码不正确
     */
    public static JT808Message decode(byte[] frame) {
        if (frame.length < 2 || frame[0] != FLAG || frame[frame.length - 1] != FLAG) {
            throw new JT808Exception("报文缺少首尾标识位 0x7E");
        }
        byte[] data = unescape(frame, 1, frame.length - 1);
        if (data.length < HEADER_LENGTH + 1) {
            throw new JT808Exception("报文长度不足: " + data.length);
        }
        int contentLength = data.length - 1;
        byte expected = checksum(data, contentLength);
        if (expected != data[contentLength]) {
            throw new JT808Exception("校验码错误: 期望 %02X，实际 %02X".formatted(expected, data[contentLength]));
        }

        ByteBuffer in = ByteBuffer.wrap(data, 0, contentLength);
        int msgId = in.getShort() & 0xFFFF;
        int properties = in.getShort() & 0xFFFF;
        byte[] phone = new byte[PHONE_BYTES];
        in.get(phone);
        int serialNo = in.getShort() & 0xFFFF;
        int packageCount = 0;
        int packageIndex = 0;
        if ((properties & SUB_PACKAGE_BIT) != 0) {
            if (in.remaining() < SUB_PACKAGE_HEADER_LENGTH) {
                throw new JT808Exception("分包消息缺少消息包封装项");
            }
            packageCount = in.getShort() & 0xFFFF;
            packageIndex = in.getShort() & 0xFFFF;
        }
        byte[] body = new byte[in.remaining()];
        in.get(body);
        JT808Header header = new JT808Header(msgId, properties & BODY_LENGTH_MASK,
                (properties >> ENCRYPTION_SHIFT) & 0x07, decodePhone(phone), serialNo, packageCount, packageIndex);
        return new JT808Message(header, body, frame);
    }

    /** 组装一条不分包、不加密的下行报文，含首尾 0x7E。 */
    public static byte[] encode(int msgId, String terminalPhoneNo, int serialNo, byte[] body) {
        if (body.length > BODY_LENGTH_MASK) {
            throw new JT808Exception("消息体超过 " + BODY_LENGTH_MASK + " 字节，需要分包: " + body.length);
        }
        ByteBuffer out = ByteBuffer.allocate(HEADER_LENGTH + body.length + 1);
        out.putShort((short) msgId)
                .putShort((short) body.length)
                .put(encodePhone(terminalPhoneNo))
                .putShort((short) serialNo)
                .put(body);
        byte[] data = out.array();
        data[data.length - 1] = checksum(data, data.length - 1);
        return escape(data);
    }

    private static byte[] escape(byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length + 8);
        out.write(FLAG);
        for (byte b : data) {
            if (b == FLAG) {
                out.write(ESCAPE);
                out.write(0x02);
            } else if (b == ESCAPE) {
                out.write(ESCAPE);
                out.write(0x01);
            } else {
                out.write(b);
            }
        }
        out.write(FLAG);
        return out.toByteArray();
    }

    private static byte[] unescape(byte[] frame, int from, int to) {
        byte[] out = new byte[to - from];
        int length = 0;
        for (int i = from; i < to; i++) {
            byte b = frame[i];
            if (b == ESCAPE) {
                byte next = ++i < to ? frame[i] : 0;
                b = switch (next) {
                    case 0x01 -> ESCAPE;
                    case 0x02 -> FLAG;
                    default -> throw new JT808Exception("非法转义序列");
                };
            }
            out[length++] = b;
        }
        return Arrays.copyOf(out, length);
    }

    private static byte checksum(byte[] data, int length) {
        byte check = 0;
        for (int i = 0; i < length; i++) {
            check ^= data[i];
        }
        return check;
    }

    private static String decodePhone(byte[] bcd) {
        String digits = HexFormat.of().withUpperCase().formatHex(bcd);
        int start = 0;
        while (start < digits.length() && digits.charAt(start) == '0') {
            start++;
        }
        return digits.substring(start);
    }

    private static byte[] encodePhone(String phone) {
        int digits = PHONE_BYTES * 2;
        if (phone.length() > digits) {
            throw new JT808Exception("终端手机号超过 " + digits + " 位: " + phone);
        }
        String padded = "0".repeat(digits - phone.length()) + phone;
        byte[] bcd = new byte[PHONE_BYTES];
        for (int i = 0; i < PHONE_BYTES; i++) {
            int high = Character.digit(padded.charAt(i * 2), 16);
            int low = Character.digit(padded.charAt(i * 2 + 1), 16);
            if (high < 0 || low < 0) {
                throw new JT808Exception("终端手机号含非法字符: " + phone);
            }
            bcd[i] = (byte) (high << 4 | low);
        }
        return bcd;
    }
}
