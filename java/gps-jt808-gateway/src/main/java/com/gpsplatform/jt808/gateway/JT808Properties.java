package com.gpsplatform.jt808.gateway;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 网关配置。
 *
 * @param eventLoopCount              处理连接的线程数，0 表示取 CPU 核数
 * @param readerIdleTimeSeconds       超过这个时间没有收到数据就断开 TCP 连接
 * @param maxFrameLength              单个 TCP 报文的最大字节数（转义后），超过时断开连接
 * @param forwardingRemoteAddress     来自这些地址的 TCP 连接只接收、不应答，格式为 host:port
 */
@ConfigurationProperties("jt808")
public record JT808Properties(
        @DefaultValue("808") int tcpPort,
        @DefaultValue("818") int udpPort,
        @DefaultValue("828") int webApiPort,
        @DefaultValue("1") int quietPeriodSeconds,
        @DefaultValue("3") int shutdownTimeoutSeconds,
        @DefaultValue("8192") int soBacklog,
        @DefaultValue("0") int eventLoopCount,
        @DefaultValue("3600") int readerIdleTimeSeconds,
        @DefaultValue("3600") int writerIdleTimeSeconds,
        @DefaultValue("3600") int allIdleTimeSeconds,
        @DefaultValue("65536") int maxFrameLength,
        @DefaultValue List<String> forwardingRemoteAddress) {

    public JT808Properties {
        if (eventLoopCount <= 0) {
            eventLoopCount = Runtime.getRuntime().availableProcessors();
        }
    }
}
