package com.gpsplatform.pubsub;

/** 消息消费者。先用 {@link #onMessage} 注册回调，再调用 {@link #subscribe} 开始消费。 */
public interface JT808Consumer extends AutoCloseable {

    @FunctionalInterface
    interface MessageCallback {
        /** @param key 消息 key，消息没有 key 时为 null */
        void accept(String key, byte[] data) throws Exception;
    }

    String topicName();

    void onMessage(MessageCallback callback);

    void subscribe();

    void unsubscribe();

    @Override
    default void close() {
        unsubscribe();
    }
}
