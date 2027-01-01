package com.gpsplatform.pubsub.rabbitmq;

import com.gpsplatform.pubsub.JT808Producer;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ShutdownSignalException;
import java.io.IOException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 在单独的线程上按顺序发送，调用方不会被网络阻塞。
 * 连接断开时消息留在有界队列里等待重连，队列满了才丢弃。
 */
public final class RabbitProducer implements JT808Producer {

    private static final Logger log = LoggerFactory.getLogger(RabbitProducer.class);
    private static final int QUEUE_CAPACITY = 100_000;
    private static final long RETRY_DELAY_MS = 1_000;
    private static final long CLOSE_TIMEOUT_MS = 10_000;

    private record Pending(String key, byte[] data) {}

    private final RabbitTopic topic;
    private final RabbitConnectionString connectionString;
    private final BlockingQueue<Pending> queue = new LinkedBlockingQueue<>(QUEUE_CAPACITY);
    private final AtomicLong dropped = new AtomicLong();
    private final Thread thread;

    private volatile boolean closing;
    private Connection connection;
    private Channel channel;

    private RabbitProducer(RabbitTopic topic, String connectionString) {
        this.topic = topic;
        this.connectionString = RabbitConnectionString.parse(connectionString);
        thread = Thread.ofPlatform().name("rabbit-sender-" + topic.topicName).start(this::run);
    }

    /** 0x0200 位置信息汇报。消息格式里没有 key，发送时传入的 key 会被忽略。 */
    public static RabbitProducer locationReport(String connectionString) {
        return new RabbitProducer(RabbitTopic.LOCATION_REPORT, connectionString);
    }

    /** 统一下发设备消息，key 为设备号。 */
    public static RabbitProducer unificationSend(String connectionString) {
        return new RabbitProducer(RabbitTopic.UNIFICATION_SEND, connectionString);
    }

    @Override
    public String topicName() {
        return topic.topicName;
    }

    @Override
    public void produce(String key, String terminalNo, byte[] data) {
        if (closing || !queue.offer(new Pending(key, data))) {
            long count = dropped.incrementAndGet();
            if (count % 1_000 == 1) {
                log.error("RabbitMQ 发送队列已满或已关闭，累计丢弃 {} 条消息", count);
            }
        }
    }

    private void run() {
        try {
            while (!closing || !queue.isEmpty()) {
                Pending message = queue.poll(200, TimeUnit.MILLISECONDS);
                if (message != null) {
                    sendWithRetry(message);
                }
            }
        } catch (InterruptedException e) {
            log.warn("关闭时仍有消息没有发送，剩余 {} 条", queue.size() + 1);
        } finally {
            disconnect();
        }
    }

    private void sendWithRetry(Pending message) throws InterruptedException {
        while (true) {
            try {
                connect();
                channel.basicPublish(topic.exchange, topic.routingKey, topic.properties(),
                        topic.encode(message.key(), message.data()));
                return;
            } catch (IOException | TimeoutException | ShutdownSignalException e) {
                log.error("发送到 RabbitMQ 交换机 {} 失败，{} ms 后重试：{}", topic.exchange, RETRY_DELAY_MS,
                        RabbitErrors.describe(e));
                disconnect();
                Thread.sleep(RETRY_DELAY_MS);
            }
        }
    }

    private void connect() throws IOException, TimeoutException {
        if (channel != null && channel.isOpen()) {
            return;
        }
        disconnect();
        connection = connectionString.factory().newConnection(connectionString.addresses());
        channel = connection.createChannel();
        channel.exchangeDeclare(topic.exchange, topic.exchangeType, true);
    }

    private void disconnect() {
        if (connection != null) {
            connection.abort();
        }
        connection = null;
        channel = null;
    }

    @Override
    public void close() {
        closing = true;
        try {
            thread.join(CLOSE_TIMEOUT_MS);
            thread.interrupt();
        } catch (InterruptedException e) {
            thread.interrupt();
            Thread.currentThread().interrupt();
        }
    }
}
