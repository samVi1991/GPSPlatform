package com.gpsplatform.pubsub;

/** 消息生产者。实现必须是线程安全的，且不能阻塞调用线程（网关会在 Netty 事件循环里调用）。 */
public interface JT808Producer extends AutoCloseable {

    String topicName();

    /**
     * @param key        消息 key，例如十进制消息 ID 或设备号
     * @param terminalNo 设备终端号，用于选择分区；不分区的实现会忽略它
     */
    void produce(String key, String terminalNo, byte[] data);

    @Override
    void close();
}
