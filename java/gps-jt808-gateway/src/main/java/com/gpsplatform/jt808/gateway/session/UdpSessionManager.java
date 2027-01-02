package com.gpsplatform.jt808.gateway.session;

import com.gpsplatform.pubsub.JT808PubSubConstants;
import com.gpsplatform.pubsub.JT808SessionPublisher;
import io.netty.channel.Channel;
import java.net.InetSocketAddress;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** UDP 会话，以终端手机号为键。会话不会过期，只能通过 WebApi 移除。 */
public class UdpSessionManager {

    private static final Logger log = LoggerFactory.getLogger(UdpSessionManager.class);

    private final Map<String, JT808Session> sessions = new ConcurrentHashMap<>();
    private final JT808SessionPublisher publisher;

    public UdpSessionManager(JT808SessionPublisher publisher) {
        this.publisher = publisher;
    }

    /** 记录终端最近一次使用的地址。首次出现或地址变化时发布上线通知。 */
    public void addOrUpdate(String terminalPhoneNo, Channel channel, InetSocketAddress sender) {
        JT808Session previous = sessions.get(terminalPhoneNo);
        if (previous != null && previous.remoteAddress().equals(sender)) {
            previous.touch();
            return;
        }
        sessions.put(terminalPhoneNo, previous == null
                ? new JT808Session(terminalPhoneNo, channel, sender)
                : new JT808Session(terminalPhoneNo, channel, sender, previous.startTime()));
        publisher.publish(JT808PubSubConstants.SESSION_ONLINE, terminalPhoneNo);
    }

    public JT808Session get(String terminalPhoneNo) {
        return sessions.get(terminalPhoneNo);
    }

    public Collection<JT808Session> getAll() {
        return List.copyOf(sessions.values());
    }

    public void remove(String terminalPhoneNo) {
        if (sessions.remove(terminalPhoneNo) != null) {
            log.info(">>>{} 下线", terminalPhoneNo);
            publisher.publish(JT808PubSubConstants.SESSION_OFFLINE, terminalPhoneNo);
        }
    }
}
