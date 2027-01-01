package com.gpsplatform.jt808.gateway.metrics;

import java.util.concurrent.atomic.LongAdder;

/** 一种传输协议的报文计数与流量，每天零点清零。 */
public class GatewayMetrics {

    private final LongAdder successCount = new LongAdder();
    private final LongAdder failCount = new LongAdder();
    private final LongAdder receivedBytes = new LongAdder();
    private final LongAdder sentBytes = new LongAdder();

    public void success() {
        successCount.increment();
    }

    public void fail() {
        failCount.increment();
    }

    public void received(int bytes) {
        receivedBytes.add(bytes);
    }

    public void sent(int bytes) {
        sentBytes.add(bytes);
    }

    public long successCount() {
        return successCount.sum();
    }

    public long failCount() {
        return failCount.sum();
    }

    public long receivedBytes() {
        return receivedBytes.sum();
    }

    public long sentBytes() {
        return sentBytes.sum();
    }

    public void reset() {
        successCount.reset();
        failCount.reset();
        receivedBytes.reset();
        sentBytes.reset();
    }
}
