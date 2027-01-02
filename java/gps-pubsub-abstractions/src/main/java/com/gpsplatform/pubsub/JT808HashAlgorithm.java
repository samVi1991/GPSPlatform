package com.gpsplatform.pubsub;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Ketama 哈希：取 MD5 摘要中第 nTime 组 4 字节，按小端序解释为无符号整数。 */
public final class JT808HashAlgorithm {

    private JT808HashAlgorithm() {}

    public static long hash(byte[] digest, int nTime) {
        return ByteBuffer.wrap(digest).order(ByteOrder.LITTLE_ENDIAN).getInt(nTime * Integer.BYTES) & 0xFFFFFFFFL;
    }

    public static byte[] computeMd5(String key) {
        try {
            return MessageDigest.getInstance("MD5").digest(key.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 不可用", e);
        }
    }
}
