package com.gpsplatform.pubsub;

import java.util.function.BiConsumer;

public interface JT808Consumer extends AutoCloseable {

    String topicName();

    void onMessage(BiConsumer<String, byte[]> callback);

    void subscribe();

    void unsubscribe();

    @Override
    default void close() {
        unsubscribe();
    }
}
