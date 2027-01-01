package com.gpsplatform.pubsub.kafka;

import com.gpsplatform.pubsub.JT808Consumer;
import com.gpsplatform.pubsub.JT808PubSubConstants;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 订阅一个主题，在独立线程上依次回调。单条消息处理失败只记日志，不影响后续消息。 */
public class KafkaMessageConsumer implements JT808Consumer {

    private static final Logger log = LoggerFactory.getLogger(KafkaMessageConsumer.class);
    private static final Duration POLL_TIMEOUT = Duration.ofMillis(500);
    private static final long RETRY_DELAY_MS = 1_000;
    private static final long STOP_TIMEOUT_MS = 10_000;

    private final String topicName;
    private final Map<String, Object> config;
    private final List<MessageCallback> callbacks = new CopyOnWriteArrayList<>();

    private volatile boolean running;
    private volatile KafkaConsumer<String, byte[]> consumer;
    private Thread thread;

    public KafkaMessageConsumer(String topicName, Map<String, Object> config) {
        this.topicName = topicName;
        this.config = config;
    }

    /** 所有上行消息，key 为十进制消息 ID。 */
    public static KafkaMessageConsumer msgId(Map<String, Object> config) {
        return new KafkaMessageConsumer(JT808PubSubConstants.JT808_TOPIC, config);
    }

    /** 终端下线通知，key 为 null。 */
    public static KafkaMessageConsumer sessionOffline(Map<String, Object> config) {
        return new KafkaMessageConsumer(JT808PubSubConstants.SESSION_OFFLINE, config);
    }

    public static KafkaMessageConsumer deviceMonitoring(Map<String, Object> config) {
        return new KafkaMessageConsumer(JT808PubSubConstants.DEVICE_MONITORING, config);
    }

    public static KafkaMessageConsumer unificationSend(Map<String, Object> config) {
        return new KafkaMessageConsumer(JT808PubSubConstants.UNIFICATION_SEND, config);
    }

    public static KafkaMessageConsumer unificationPushToWebSocket(Map<String, Object> config) {
        return new KafkaMessageConsumer(JT808PubSubConstants.UNIFICATION_PUSH_TO_WEBSOCKET, config);
    }

    @Override
    public String topicName() {
        return topicName;
    }

    @Override
    public void onMessage(MessageCallback callback) {
        callbacks.add(callback);
    }

    @Override
    public synchronized void subscribe() {
        if (running) {
            return;
        }
        KafkaConsumer<String, byte[]> created =
                new KafkaConsumer<>(config, new StringDeserializer(), new ByteArrayDeserializer());
        created.subscribe(List.of(topicName));
        consumer = created;
        running = true;
        thread = Thread.ofPlatform().name("kafka-consumer-" + topicName).start(() -> run(created));
    }

    @Override
    public synchronized void unsubscribe() {
        if (!running) {
            return;
        }
        running = false;
        consumer.wakeup();
        if (Thread.currentThread() == thread) {
            return;
        }
        try {
            thread.join(STOP_TIMEOUT_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void run(KafkaConsumer<String, byte[]> source) {
        try (source) {
            while (running) {
                try {
                    for (ConsumerRecord<String, byte[]> message : source.poll(POLL_TIMEOUT)) {
                        dispatch(message);
                    }
                } catch (WakeupException e) {
                    log.debug("停止消费主题 {}", topicName);
                } catch (RuntimeException e) {
                    log.error("消费主题 {} 失败，{} ms 后重试", topicName, RETRY_DELAY_MS, e);
                    Thread.sleep(RETRY_DELAY_MS);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void dispatch(ConsumerRecord<String, byte[]> message) {
        if (log.isDebugEnabled()) {
            log.debug("Topic: {} Key: {} Partition: {} Offset: {} Length: {}", message.topic(), message.key(),
                    message.partition(), message.offset(), message.serializedValueSize());
        }
        for (MessageCallback callback : callbacks) {
            try {
                callback.accept(message.key(), message.value());
            } catch (Exception e) {
                log.error("处理消息失败 {}-{}@{}", message.topic(), message.partition(), message.offset(), e);
            }
        }
    }
}
