package com.gpsplatform.pubsub.rabbitmq;

import com.rabbitmq.client.Address;
import com.rabbitmq.client.ConnectionFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * EasyNetQ 格式的连接串，例如 {@code host=10.0.0.1:5672,10.0.0.2;virtualHost=/;username=guest;password=guest}。
 * 参数名不区分大小写，默认值与 EasyNetQ 3.3.0 相同。
 */
public final class RabbitConnectionString {

    private static final Logger log = LoggerFactory.getLogger(RabbitConnectionString.class);

    private final List<Address> addresses;
    private final ConnectionFactory factory;
    private final int prefetchCount;

    private RabbitConnectionString(List<Address> addresses, ConnectionFactory factory, int prefetchCount) {
        this.addresses = addresses;
        this.factory = factory;
        this.prefetchCount = prefetchCount;
    }

    public static RabbitConnectionString parse(String text) {
        String hosts = null;
        int port = ConnectionFactory.DEFAULT_AMQP_PORT;
        int prefetchCount = 50;
        ConnectionFactory factory = new ConnectionFactory();
        factory.setRequestedHeartbeat(10);
        factory.setConnectionTimeout(10_000);
        // 断线后由生产者和消费者自己重连，首次连接失败也走同一条路径。
        factory.setAutomaticRecoveryEnabled(false);

        for (String part : text.split(";")) {
            if (part.isBlank()) {
                continue;
            }
            int separator = part.indexOf('=');
            if (separator < 0) {
                throw new IllegalArgumentException("RabbitMQ 连接串格式错误，缺少等号");
            }
            String name = part.substring(0, separator).strip();
            String value = part.substring(separator + 1).strip();
            switch (name.toLowerCase(Locale.ROOT)) {
                case "host" -> hosts = value;
                case "port" -> port = Integer.parseInt(value);
                case "virtualhost" -> factory.setVirtualHost(value);
                case "username" -> factory.setUsername(value);
                case "password" -> factory.setPassword(value);
                case "requestedheartbeat" -> factory.setRequestedHeartbeat(Integer.parseInt(value));
                case "prefetchcount" -> prefetchCount = Integer.parseInt(value);
                case "timeout" -> factory.setConnectionTimeout(Integer.parseInt(value) * 1_000);
                default -> log.warn("忽略不支持的 RabbitMQ 连接参数 {}", name);
            }
        }
        if (hosts == null || hosts.isEmpty()) {
            throw new IllegalArgumentException("RabbitMQ 连接串缺少 host");
        }
        List<Address> addresses = new ArrayList<>();
        for (String host : hosts.split(",")) {
            Address address = Address.parseAddress(host.strip());
            addresses.add(address.getPort() == ConnectionFactory.USE_DEFAULT_PORT
                    ? new Address(address.getHost(), port) : address);
        }
        return new RabbitConnectionString(List.copyOf(addresses), factory, prefetchCount);
    }

    List<Address> addresses() {
        return addresses;
    }

    ConnectionFactory factory() {
        return factory;
    }

    int prefetchCount() {
        return prefetchCount;
    }
}
