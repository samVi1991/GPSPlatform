package com.gpsplatform.pubsub.kafka;

import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 把 {@link KafkaProducer#send} 放到单独的线程上执行。
 *
 * <p>{@code send} 在拿不到元数据时会阻塞最长 max.block.ms，不能直接在 Netty 事件循环里调用。
 * 单线程加有界队列保证消息有序，并且 Kafka 长时间不可用时只丢弃消息，不会耗尽内存。
 */
final class KafkaSender implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(KafkaSender.class);
    private static final int QUEUE_CAPACITY = 100_000;
    private static final long MAX_BLOCK_MS = 5_000;
    private static final long CLOSE_TIMEOUT_SECONDS = 10;

    private final KafkaProducer<String, byte[]> producer;
    private final ThreadPoolExecutor executor;
    private final AtomicLong dropped = new AtomicLong();

    KafkaSender(String name, Map<String, Object> config) {
        Map<String, Object> merged = KafkaClients.withDefaults(config, Map.of(
                ProducerConfig.MAX_BLOCK_MS_CONFIG, MAX_BLOCK_MS));
        producer = new KafkaProducer<>(merged, new StringSerializer(), new ByteArraySerializer());
        executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>(QUEUE_CAPACITY),
                Thread.ofPlatform().name("kafka-sender-" + name).factory());
    }

    void execute(Runnable task) {
        try {
            executor.execute(task);
        } catch (RejectedExecutionException e) {
            long count = dropped.incrementAndGet();
            if (count % 1_000 == 1) {
                log.error("Kafka 发送队列已满或已关闭，累计丢弃 {} 条消息", count);
            }
        }
    }

    void send(ProducerRecord<String, byte[]> message) {
        execute(() -> sendNow(message));
    }

    /** 只能在发送线程上调用。 */
    void sendNow(ProducerRecord<String, byte[]> message) {
        try {
            producer.send(message, (metadata, e) -> {
                if (e != null) {
                    log.error("发送到主题 {} 失败，key={}", message.topic(), message.key(), e);
                }
            });
        } catch (RuntimeException e) {
            log.error("发送到主题 {} 失败，key={}", message.topic(), message.key(), e);
        }
    }

    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                log.warn("关闭时仍有 {} 条消息没有发送", executor.shutdownNow().size());
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        producer.close(java.time.Duration.ofSeconds(CLOSE_TIMEOUT_SECONDS));
    }
}
