package com.gpsplatform.dispatcher;

import java.util.concurrent.CompletableFuture;

/**
 * 设备监控(点名)分发器
 */
public interface DeviceMonitoringDispatcher {
    CompletableFuture<Void> sendAsync(String deviceKey, byte[] data);
}
