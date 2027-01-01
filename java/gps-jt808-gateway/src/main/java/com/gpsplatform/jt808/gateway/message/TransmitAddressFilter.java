package com.gpsplatform.jt808.gateway.message;

import com.gpsplatform.jt808.gateway.JT808Properties;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** 转发过滤表：来自表中地址的 TCP 连接是其他平台转发的数据，只接收不应答。键为 ip:port。 */
@Component
public class TransmitAddressFilter {

    private final Set<String> configured;
    private final Set<String> addresses = ConcurrentHashMap.newKeySet();

    public TransmitAddressFilter(JT808Properties properties) {
        configured = Set.copyOf(properties.forwardingRemoteAddress());
        addresses.addAll(configured);
    }

    public boolean contains(InetSocketAddress address) {
        return !addresses.isEmpty() && addresses.contains(format(address));
    }

    public boolean add(String address) {
        return addresses.add(address);
    }

    public boolean isConfigured(String address) {
        return configured.contains(address);
    }

    public boolean remove(String address) {
        return addresses.remove(address);
    }

    public List<String> getAll() {
        return List.copyOf(addresses);
    }

    public static String format(InetSocketAddress address) {
        String host = address.getAddress() == null ? address.getHostString() : address.getAddress().getHostAddress();
        return (host.indexOf(':') >= 0 ? "[" + host + "]" : host) + ":" + address.getPort();
    }
}
