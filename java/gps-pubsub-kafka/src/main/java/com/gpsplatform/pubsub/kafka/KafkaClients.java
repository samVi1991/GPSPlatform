package com.gpsplatform.pubsub.kafka;

import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.CommonClientConfigs;
import org.apache.kafka.clients.consumer.ConsumerConfig;

/** 构造 Kafka 客户端配置。 */
public final class KafkaClients {

    private KafkaClients() {}

    public static Map<String, Object> producerConfig(String bootstrapServers) {
        return Map.of(CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
    }

    public static Map<String, Object> consumerConfig(String bootstrapServers, String groupId) {
        return Map.of(
                CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ConsumerConfig.GROUP_ID_CONFIG, groupId,
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, true);
    }

    static Map<String, Object> withDefaults(Map<String, Object> config, Map<String, Object> defaults) {
        Map<String, Object> merged = new HashMap<>(defaults);
        merged.putAll(config);
        return merged;
    }
}
