package com.gpsplatform.jt808.gateway.session;

import io.netty.channel.Channel;
import java.net.InetSocketAddress;
import java.time.OffsetDateTime;

/** 一个在线终端。UDP 终端共用同一个 channel，靠 remoteAddress 区分。 */
public final class JT808Session {

    private final String terminalPhoneNo;
    private final Channel channel;
    private final InetSocketAddress remoteAddress;
    private final OffsetDateTime startTime;
    private volatile OffsetDateTime lastActiveTime;

    JT808Session(String terminalPhoneNo, Channel channel, InetSocketAddress remoteAddress) {
        this(terminalPhoneNo, channel, remoteAddress, OffsetDateTime.now());
    }

    JT808Session(String terminalPhoneNo, Channel channel, InetSocketAddress remoteAddress, OffsetDateTime startTime) {
        this.terminalPhoneNo = terminalPhoneNo;
        this.channel = channel;
        this.remoteAddress = remoteAddress;
        this.startTime = startTime;
        this.lastActiveTime = OffsetDateTime.now();
    }

    public String terminalPhoneNo() {
        return terminalPhoneNo;
    }

    public Channel channel() {
        return channel;
    }

    public InetSocketAddress remoteAddress() {
        return remoteAddress;
    }

    public OffsetDateTime startTime() {
        return startTime;
    }

    public OffsetDateTime lastActiveTime() {
        return lastActiveTime;
    }

    void touch() {
        lastActiveTime = OffsetDateTime.now();
    }
}
