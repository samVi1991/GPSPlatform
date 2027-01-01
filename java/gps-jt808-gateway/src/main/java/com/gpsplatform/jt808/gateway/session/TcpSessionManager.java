package com.gpsplatform.jt808.gateway.session;

import com.gpsplatform.pubsub.JT808PubSubConstants;
import com.gpsplatform.pubsub.JT808SessionPublisher;
import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * TCP 会话，以终端手机号为键。一个连接可以承载多个终端（例如其他平台转发过来的数据）。
 *
 * <p>终端已在线时不会被新连接替换，要等旧连接断开后才能重新上线，与 C# 版一致。
 */
public class TcpSessionManager {

    private static final Logger log = LoggerFactory.getLogger(TcpSessionManager.class);
    /** 连接上的全部终端，使断线时不必遍历所有会话。 */
    private static final AttributeKey<Set<String>> TERMINALS = AttributeKey.valueOf(TcpSessionManager.class, "terminals");

    private final Map<String, JT808Session> sessions = new ConcurrentHashMap<>();
    private final JT808SessionPublisher publisher;

    public TcpSessionManager(JT808SessionPublisher publisher) {
        this.publisher = publisher;
    }

    public void addIfAbsent(String terminalPhoneNo, Channel channel) {
        if (sessions.containsKey(terminalPhoneNo)) {
            return;
        }
        JT808Session session = new JT808Session(terminalPhoneNo, channel, (InetSocketAddress) channel.remoteAddress());
        if (sessions.putIfAbsent(terminalPhoneNo, session) == null) {
            terminals(channel).add(terminalPhoneNo);
            publisher.publish(JT808PubSubConstants.SESSION_ONLINE, terminalPhoneNo);
        }
    }

    public JT808Session get(String terminalPhoneNo) {
        return sessions.get(terminalPhoneNo);
    }

    public Collection<JT808Session> getAll() {
        return List.copyOf(sessions.values());
    }

    /** 该连接上是否有多个终端。 */
    public boolean isShared(Channel channel) {
        return terminals(channel).size() > 1;
    }

    public void heartbeat(String terminalPhoneNo) {
        JT808Session session = sessions.get(terminalPhoneNo);
        if (session != null) {
            session.touch();
        }
    }

    /** 移除终端以及同一连接上的其他终端，返回被移除的会话；终端不在线时返回 null。 */
    public JT808Session remove(String terminalPhoneNo) {
        JT808Session session = sessions.get(terminalPhoneNo);
        if (session != null) {
            removeByChannel(session.channel());
        }
        return session;
    }

    public void removeByChannel(Channel channel) {
        Set<String> terminals = terminals(channel);
        List<String> removed = new ArrayList<>();
        for (String terminal : terminals) {
            JT808Session session = sessions.get(terminal);
            if (session != null && session.channel() == channel && sessions.remove(terminal, session)) {
                removed.add(terminal);
            }
            terminals.remove(terminal);
        }
        if (!removed.isEmpty()) {
            String value = String.join(",", removed);
            log.info(">>>{} 下线", value);
            publisher.publish(JT808PubSubConstants.SESSION_OFFLINE, value);
        }
    }

    private static Set<String> terminals(Channel channel) {
        var attribute = channel.attr(TERMINALS);
        Set<String> terminals = attribute.get();
        if (terminals == null) {
            Set<String> created = ConcurrentHashMap.newKeySet();
            Set<String> existing = attribute.setIfAbsent(created);
            terminals = existing == null ? created : existing;
        }
        return terminals;
    }
}
