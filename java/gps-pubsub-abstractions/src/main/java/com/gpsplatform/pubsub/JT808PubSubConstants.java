package com.gpsplatform.pubsub;

public final class JT808PubSubConstants {

    private JT808PubSubConstants() {}

    /** 所有上行消息共用的主题，key 为十进制消息 ID。 */
    public static final String JT808_TOPIC = "jt808";
    /** {@link #JT808_TOPIC} 的分区数。 */
    public static final int JT808_TOPIC_PARTITIONS = 8;
    /** 统一下发设备消息 */
    public static final String UNIFICATION_SEND = "UnificationSend";
    /** 统一推送到 WebSocket */
    public static final String UNIFICATION_PUSH_TO_WEBSOCKET = "UnificationPushToWebSocket";
    /** 设备监控（点名） */
    public static final String DEVICE_MONITORING = "DeviceMonitoring";
    /** 终端上线，value 为手机号 */
    public static final String SESSION_ONLINE = "JT808SessionOnline";
    /** 终端下线，value 为手机号，同一连接上有多个终端时以逗号拼接 */
    public static final String SESSION_OFFLINE = "JT808SessionOffline";
}
