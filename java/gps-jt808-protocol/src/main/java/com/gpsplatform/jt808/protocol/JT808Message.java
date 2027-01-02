package com.gpsplatform.jt808.protocol;

/**
 * 一条已校验的上行消息。
 *
 * @param body     反转义后的消息体
 * @param original 含首尾 0x7E、保留转义的原始报文
 */
public record JT808Message(JT808Header header, byte[] body, byte[] original) {}
