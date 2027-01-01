package com.gpsplatform.dispatcher;

import java.util.concurrent.CompletableFuture;

/**
 * 源包分发器
 */
public interface SourcePackageDispatcher {
    CompletableFuture<Void> sendAsync(byte[] data);
}
