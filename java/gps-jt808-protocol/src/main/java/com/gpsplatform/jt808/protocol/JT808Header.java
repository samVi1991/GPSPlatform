package com.gpsplatform.jt808.protocol;

/**
 * 消息头。
 *
 * @param terminalPhoneNo 已去掉前导 0 的终端手机号
 * @param packageCount    分包总数，非分包消息为 0
 * @param packageIndex    分包序号（从 1 开始），非分包消息为 0
 */
public record JT808Header(int msgId, int bodyLength, int encryption, String terminalPhoneNo, int serialNo,
                          int packageCount, int packageIndex) {

    public boolean subPackage() {
        return packageCount > 0;
    }
}
