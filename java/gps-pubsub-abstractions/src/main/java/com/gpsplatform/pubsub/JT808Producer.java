package com.gpsplatform.pubsub;

import java.util.concurrent.CompletableFuture;

public interface JT808Producer extends AutoCloseable {

    String topicName();

    CompletableFuture<Void> produceAsync(String msgId, String terminalNo, byte[] data);

    @Override
    default void close() {}
}
