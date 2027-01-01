package com.gpsplatform.jt808.nettyserver;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param host                监听地址，空表示全部地址
 * @param maxFrameLength      单个报文的最大字节数（转义后），超过时断开连接
 * @param ipWhiteListDisabled 名称与含义相反：为 true 时才检查白名单。沿用 C# 版的行为，避免迁移配置后效果颠倒
 */
@ConfigurationProperties("netty")
public record NettyOptions(
        @DefaultValue("") String host,
        @DefaultValue("6566") int port,
        @DefaultValue("3600") int readerIdleTimeSeconds,
        @DefaultValue("3600") int writerIdleTimeSeconds,
        @DefaultValue("3600") int allIdleTimeSeconds,
        @DefaultValue("65536") int maxFrameLength,
        @DefaultValue List<String> ipWhiteList,
        @DefaultValue("false") boolean ipWhiteListDisabled) {}
