package com.gpsplatform.pubsub.kafka;

import com.gpsplatform.pubsub.JT808HashAlgorithm;
import com.gpsplatform.pubsub.JT808Producer;
import com.gpsplatform.pubsub.JT808PubSubConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.concurrent.CompletableFuture;

public class JT808KafkaProducer implements JT808Producer {

    private static final Logger log = LoggerFactory.getLogger(JT808KafkaProducer.class);

    private final KafkaTemplate<String, byte[]> kafkaTemplate;
    private final String topicName;
    private final int partitionCount;

    public JT808KafkaProducer(KafkaTemplate<String, byte[]> kafkaTemplate) {
        this(kafkaTemplate, JT808PubSubConstants.JT808_TOPIC_NAME, 1);
    }

    public JT808KafkaProducer(KafkaTemplate<String, byte[]> kafkaTemplate, String topicName, int partitionCount) {
        this.kafkaTemplate = kafkaTemplate;
        this.topicName = topicName;
        this.partitionCount = Math.max(1, partitionCount);
    }

    @Override
    public String topicName() {
        return topicName;
    }

    @Override
    public CompletableFuture<Void> produceAsync(String msgId, String terminalNo, byte[] data) {
        int partition = JT808HashAlgorithm.partitionFor(terminalNo, partitionCount);
        String key = msgId + ":" + terminalNo;
        return kafkaTemplate.send(topicName, partition, key, data)
                .thenAccept(result -> log.debug("Sent JT808 msgId={} terminalNo={} to topic={} partition={}",
                        msgId, terminalNo, topicName, partition))
                .exceptionally(ex -> {
                    log.error("Failed to send JT808 msgId={} terminalNo={} to Kafka", msgId, terminalNo, ex);
                    return null;
                });
    }
}
