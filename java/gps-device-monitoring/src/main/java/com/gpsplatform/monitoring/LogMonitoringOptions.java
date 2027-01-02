package com.gpsplatform.monitoring;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * 点名配置。JSON 字段名与 C# 版的 LogMonitioringOptions.json 相同（包括其中的拼写）。
 *
 * @param data            设备号，以逗号隔开；包含 all 时监控全部设备
 * @param monitoringTime  监控时长，单位小时，从开启后收到第一条消息时算起
 * @param monitoringStatus 是否开启
 */
record LogMonitoringOptions(
        @JsonProperty("Data") String data,
        @JsonProperty("MonitoringTime") Integer monitoringTime,
        @JsonProperty("MonitoringStatus") boolean monitoringStatus) {

    LogMonitoringOptions {
        data = data == null ? "" : data;
        monitoringTime = monitoringTime == null ? 1 : monitoringTime;
    }

    boolean includes(String deviceKey) {
        List<String> keys = List.of(data.split(","));
        return keys.contains("all") || (deviceKey != null && keys.contains(deviceKey));
    }

    LogMonitoringOptions stopped() {
        return new LogMonitoringOptions(data, monitoringTime, false);
    }
}
