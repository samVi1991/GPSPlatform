package com.gpsplatform.pubsub.kafka;

import com.gpsplatform.pubsub.JT808Producer;
import com.gpsplatform.pubsub.JT808PubSubConstants;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 写入单个主题、由 Kafka 按 key 选择分区的生产者。 */
public class KafkaKeyedProducer implements JT808Producer {

    private final String topicName;
    private final KafkaSender sender;

    public KafkaKeyedProducer(String topicName, Map<String, Object> config) {
        this.topicName = topicName;
        sender = new KafkaSender(topicName, config);
    }

    /** 设备监控（点名）分发，key 为设备号。 */
    public static KafkaKeyedProducer deviceMonitoring(Map<String, Object> config) {
        return new KafkaKeyedProducer(JT808PubSubConstants.DEVICE_MONITORING, config);
    }

    /** 统一下发设备消息，key 为设备号。 */
    public static KafkaKeyedProducer unificationSend(Map<String, Object> config) {
        return new KafkaKeyedProducer(JT808PubSubConstants.UNIFICATION_SEND, config);
    }

    /** 统一推送 WebSocket。 */
    public static KafkaKeyedProducer unificationPushToWebSocket(Map<String, Object> config) {
        return new KafkaKeyedProducer(JT808PubSubConstants.UNIFICATION_PUSH_TO_WEBSOCKET, config);
    }

    @Override
    public String topicName() {
        return topicName;
    }

    @Override
    public void produce(String key, String terminalNo, byte[] data) {
        sender.send(new ProducerRecord<>(topicName, key, data));
    }

    @Override
    public void close() {
        sender.close();
    }
}
