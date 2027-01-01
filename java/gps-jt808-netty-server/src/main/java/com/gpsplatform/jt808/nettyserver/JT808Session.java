package com.gpsplatform.jt808.nettyserver;

import io.netty.channel.Channel;
import java.time.Instant;

public final class JT808Session {

    private final Channel channel;
    private final String terminalPhoneNo;
    private final Instant startTime = Instant.now();
    private volatile Instant lastActiveTime = startTime;

    JT808Session(Channel channel, String terminalPhoneNo) {
        this.channel = channel;
        this.terminalPhoneNo = terminalPhoneNo;
    }

    public String id() {
        return channel.id().asShortText();
    }

    public Channel channel() {
        return channel;
    }

    public String terminalPhoneNo() {
        return terminalPhoneNo;
    }

    public Instant startTime() {
        return startTime;
    }

    public Instant lastActiveTime() {
        return lastActiveTime;
    }

    void touch() {
        lastActiveTime = Instant.now();
    }
}
