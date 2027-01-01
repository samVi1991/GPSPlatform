package com.gpsplatform.jt808.protocol;

/** 平台用到的 JT/T 808-2013 消息 ID。 */
public final class JT808MsgId {

    private JT808MsgId() {}

    /** 终端通用应答 */
    public static final int TERMINAL_GENERAL_REPLY = 0x0001;
    /** 终端心跳 */
    public static final int HEARTBEAT = 0x0002;
    /** 终端注销 */
    public static final int TERMINAL_LOGOUT = 0x0003;
    /** 终端注册 */
    public static final int TERMINAL_REGISTER = 0x0100;
    /** 终端鉴权 */
    public static final int TERMINAL_AUTH = 0x0102;
    /** 位置信息汇报 */
    public static final int LOCATION_REPORT = 0x0200;
    /** 定位数据批量上传 */
    public static final int LOCATION_BATCH_UPLOAD = 0x0704;
    /** 数据上行透传 */
    public static final int UPLINK_PASS_THROUGH = 0x0900;
    /** 平台通用应答 */
    public static final int PLATFORM_GENERAL_REPLY = 0x8001;
    /** 终端注册应答 */
    public static final int TERMINAL_REGISTER_REPLY = 0x8100;

    /** 消息队列以十进制字符串作为 key，例如 0x0200 为 "512"。 */
    public static String toKey(int msgId) {
        return Integer.toString(msgId);
    }
}
