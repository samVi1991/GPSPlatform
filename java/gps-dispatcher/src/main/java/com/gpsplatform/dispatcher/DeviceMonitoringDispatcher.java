package com.gpsplatform.dispatcher;

/** 设备监控（点名）分发器：把某台设备的报文交给监控消费者。 */
@FunctionalInterface
public interface DeviceMonitoringDispatcher {

    void send(String deviceKey, byte[] data);
}
