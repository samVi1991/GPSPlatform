package com.gpsplatform.samples;

import com.gpsplatform.jt808.protocol.JT808MsgId;
import com.gpsplatform.pubsub.JT808Consumer;
import com.gpsplatform.pubsub.JT808Producer;
import com.gpsplatform.pubsub.JT808PubSubConstants;
import com.gpsplatform.pubsub.JT808SessionPublisher;
import com.gpsplatform.pubsub.kafka.JT808MsgIdProducer;
import com.gpsplatform.pubsub.kafka.KafkaClients;
import com.gpsplatform.pubsub.kafka.KafkaKeyedProducer;
import com.gpsplatform.pubsub.kafka.KafkaMessageConsumer;
import com.gpsplatform.pubsub.kafka.KafkaSessionPublisher;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** 向各个 Kafka 主题发送样例消息，并打印收到的消息。 */
@Configuration
@Profile("kafka")
class KafkaSample {

    private static final Logger log = LoggerFactory.getLogger(KafkaSample.class);
    private static final String GROUP_ID = "test";

    private final Map<String, Object> producerConfig;
    private final Map<String, Object> consumerConfig;

    KafkaSample(@Value("${gps.kafka.bootstrap-servers}") String bootstrapServers) {
        producerConfig = KafkaClients.producerConfig(bootstrapServers);
        consumerConfig = KafkaClients.consumerConfig(bootstrapServers, GROUP_ID);
    }

    @Bean
    JT808Producer msgIdProducer() {
        return new JT808MsgIdProducer(producerConfig);
    }

    @Bean
    JT808Producer pushProducer() {
        return KafkaKeyedProducer.unificationPushToWebSocket(producerConfig);
    }

    @Bean
    JT808SessionPublisher sessionPublisher() {
        return new KafkaSessionPublisher(producerConfig);
    }

    @Bean
    JT808Consumer msgIdConsumer() {
        return KafkaMessageConsumer.msgId(consumerConfig);
    }

    @Bean
    JT808Consumer pushConsumer() {
        return KafkaMessageConsumer.unificationPushToWebSocket(consumerConfig);
    }

    @Bean
    JT808Consumer sessionConsumer() {
        return KafkaMessageConsumer.sessionOffline(consumerConfig);
    }

    @Bean
    ApplicationRunner run(JT808Producer msgIdProducer, JT808Producer pushProducer,
            JT808SessionPublisher sessionPublisher, List<JT808Consumer> consumers) {
        return args -> {
            for (JT808Consumer consumer : consumers) {
                consumer.onMessage((key, data) ->
                        log.info("收到 {} key={} {}", consumer.topicName(), key, HexFormat.of().formatHex(data)));
                consumer.subscribe();
            }
            String location = JT808MsgId.toKey(JT808MsgId.LOCATION_REPORT);
            msgIdProducer.produce(location, "1234567890", new byte[] {0, 1, 2, 3});
            msgIdProducer.produce(location, "4534567896", new byte[] {0, 1, 2, 3, 4});
            msgIdProducer.produce(JT808MsgId.toKey(JT808MsgId.TERMINAL_REGISTER_REPLY), "123456",
                    new byte[] {1, 2, 3, 4, 5, 6});
            pushProducer.produce(JT808PubSubConstants.UNIFICATION_PUSH_TO_WEBSOCKET, "123456",
                    new byte[] {1, 2, 3, 4, 5});
            sessionPublisher.publish(JT808PubSubConstants.SESSION_OFFLINE, "13812345678,13812345679");
            log.info("样例消息已发送");
        };
    }
}
