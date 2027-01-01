package com.gpsplatform.jt808.nettyserver;

import io.netty.channel.Channel;
import io.netty.channel.ChannelId;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 终端鉴权后才有会话，一个连接对应一个终端。 */
@Component
public class SessionManager {

    private static final Logger log = LoggerFactory.getLogger(SessionManager.class);

    private final Map<String, JT808Session> byPhone = new ConcurrentHashMap<>();
    private final Map<ChannelId, JT808Session> byChannel = new ConcurrentHashMap<>();

    /** 手机号或连接已经有会话时忽略。 */
    synchronized void register(String terminalPhoneNo, Channel channel) {
        if (byPhone.containsKey(terminalPhoneNo) || byChannel.containsKey(channel.id())) {
            return;
        }
        JT808Session session = new JT808Session(channel, terminalPhoneNo);
        byPhone.put(terminalPhoneNo, session);
        byChannel.put(channel.id(), session);
    }

    public JT808Session find(String terminalPhoneNo) {
        return byPhone.get(terminalPhoneNo);
    }

    public int count() {
        return byPhone.size();
    }

    void heartbeat(String terminalPhoneNo) {
        JT808Session session = byPhone.get(terminalPhoneNo);
        if (session != null && session.channel().isActive()) {
            session.touch();
        }
    }

    /** 终端注销：只移除会话，连接由终端自己断开。 */
    synchronized void removeByPhone(String terminalPhoneNo) {
        JT808Session session = byPhone.remove(terminalPhoneNo);
        if (session != null) {
            byChannel.remove(session.channel().id());
            log.info("{} {} 注销", session.id(), terminalPhoneNo);
        }
    }

    synchronized void removeByChannel(Channel channel) {
        JT808Session session = byChannel.remove(channel.id());
        if (session != null) {
            byPhone.remove(session.terminalPhoneNo());
            log.info("{} {} 断开", session.id(), session.terminalPhoneNo());
        }
    }

    @Scheduled(fixedRateString = "${netty.online-log-interval:PT5M}")
    void logOnline() {
        log.info("在线数 {} {}", count(), byPhone.keySet());
    }
}
