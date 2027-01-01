package com.gpsplatform.dispatcher;

import com.gpsplatform.pubsub.JT808Producer;

import java.util.concurrent.CompletableFuture;

public class KafkaDeviceMonitoringDispatcher implements DeviceMonitoringDispatcher {

    private final JT808Producer producer;

    public KafkaDeviceMonitoringDispatcher(JT808Producer producer) {
        this.producer = producer;
    }

    @Override
    public CompletableFuture<Void> sendAsync(String deviceKey, byte[] data) {
        return producer.produceAsync("DeviceMonitoring", deviceKey, data);
    }
}
