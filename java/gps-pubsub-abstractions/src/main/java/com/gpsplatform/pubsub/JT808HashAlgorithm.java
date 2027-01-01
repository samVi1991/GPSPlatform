package com.gpsplatform.pubsub;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Ketama MD5 consistent hash algorithm for Kafka partition routing.
 */
public final class JT808HashAlgorithm {

    private JT808HashAlgorithm() {}

    public static long hash(byte[] digest, int nTime) {
        long rv = ((long) (digest[3 + nTime * 4] & 0xFF) << 24)
                | ((long) (digest[2 + nTime * 4] & 0xFF) << 16)
                | ((long) (digest[1 + nTime * 4] & 0xFF) << 8)
                | ((long) (digest[nTime * 4] & 0xFF));
        return rv & 0xffffffffL;
    }

    public static long hash(byte[] digest) {
        return hash(digest, 1);
    }

    public static byte[] computeMd5(String key) {
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            return md5.digest(key.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 algorithm unavailable", e);
        }
    }

    public static int partitionFor(String terminalNo, int partitionCount) {
        if (partitionCount <= 0) {
            throw new IllegalArgumentException("partitionCount must be positive");
        }
        long h = hash(computeMd5(terminalNo));
        return (int) (h % partitionCount);
    }
}
