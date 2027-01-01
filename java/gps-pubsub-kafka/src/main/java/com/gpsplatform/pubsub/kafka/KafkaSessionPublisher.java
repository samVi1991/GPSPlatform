package com.gpsplatform.pubsub.kafka;

import com.gpsplatform.pubsub.JT808SessionPublisher;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 把终端上下线通知写入 Kafka，消息没有 key。 */
public class KafkaSessionPublisher implements JT808SessionPublisher, AutoCloseable {

    private final KafkaSender sender;

    public KafkaSessionPublisher(Map<String, Object> config) {
        sender = new KafkaSender("session", config);
    }

    @Override
    public void publish(String topicName, String value) {
        sender.send(new ProducerRecord<>(topicName, value.getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public void close() {
        sender.close();
    }
}
