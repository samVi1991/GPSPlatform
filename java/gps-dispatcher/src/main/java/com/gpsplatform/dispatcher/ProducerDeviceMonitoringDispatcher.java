package com.gpsplatform.dispatcher;

import com.gpsplatform.pubsub.JT808Producer;
import com.gpsplatform.pubsub.JT808PubSubConstants;

/** 通过消息队列实现的设备监控分发器，key 为设备号。 */
public class ProducerDeviceMonitoringDispatcher implements DeviceMonitoringDispatcher {

    private final JT808Producer producer;

    public ProducerDeviceMonitoringDispatcher(JT808Producer producer) {
        if (!JT808PubSubConstants.DEVICE_MONITORING.equals(producer.topicName())) {
            throw new IllegalArgumentException("生产者的主题应为 " + JT808PubSubConstants.DEVICE_MONITORING
                    + "，实际为 " + producer.topicName());
        }
        this.producer = producer;
    }

    @Override
    public void send(String deviceKey, byte[] data) {
        producer.produce(deviceKey, deviceKey, data);
    }
}
