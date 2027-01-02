package com.gpsplatform.pubsub.rabbitmq;

import com.gpsplatform.pubsub.JT808Consumer;
import com.rabbitmq.client.AMQP.BasicProperties;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.DefaultConsumer;
import com.rabbitmq.client.Envelope;
import com.rabbitmq.client.ShutdownSignalException;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 依次处理队列里的消息，全部回调执行完才确认。回调抛出异常时消息转入错误队列，不会反复重投。 */
public final class RabbitConsumer implements JT808Consumer {

    private static final Logger log = LoggerFactory.getLogger(RabbitConsumer.class);
    private static final long RETRY_DELAY_MS = 1_000;
    private static final long STOP_TIMEOUT_MS = 10_000;

    private final RabbitTopic topic;
    private final RabbitConnectionString connectionString;
    private final List<MessageCallback> callbacks = new CopyOnWriteArrayList<>();
    private Thread thread;

    private RabbitConsumer(RabbitTopic topic, String connectionString) {
        this.topic = topic;
        this.connectionString = RabbitConnectionString.parse(connectionString);
    }

    /** 0x0200 位置信息汇报，回调里的 key 固定为队列名 512fanout。 */
    public static RabbitConsumer locationReport(String connectionString) {
        return new RabbitConsumer(RabbitTopic.LOCATION_REPORT, connectionString);
    }

    /** 统一下发设备消息，key 为设备号。 */
    public static RabbitConsumer unificationSend(String connectionString) {
        return new RabbitConsumer(RabbitTopic.UNIFICATION_SEND, connectionString);
    }

    @Override
    public String topicName() {
        return topic.topicName;
    }

    @Override
    public void onMessage(MessageCallback callback) {
        callbacks.add(callback);
    }

    @Override
    public synchronized void subscribe() {
        if (thread == null) {
            thread = Thread.ofPlatform().name("rabbit-consumer-" + topic.topicName).start(this::run);
        }
    }

    @Override
    public synchronized void unsubscribe() {
        if (thread == null) {
            return;
        }
        thread.interrupt();
        try {
            thread.join(STOP_TIMEOUT_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        thread = null;
    }

    private void run() {
        try {
            while (true) {
                try {
                    consumeUntilDisconnected();
                } catch (IOException | TimeoutException | ShutdownSignalException e) {
                    log.error("消费 RabbitMQ 队列 {} 失败，{} ms 后重试：{}", topic.queue, RETRY_DELAY_MS,
                            RabbitErrors.describe(e));
                }
                Thread.sleep(RETRY_DELAY_MS);
            }
        } catch (InterruptedException e) {
            log.debug("停止消费队列 {}", topic.queue);
        }
    }

    private void consumeUntilDisconnected() throws IOException, TimeoutException, InterruptedException {
        Connection connection = connectionString.factory().newConnection(connectionString.addresses());
        try {
            Channel channel = connection.createChannel();
            channel.exchangeDeclare(topic.exchange, topic.exchangeType, true);
            channel.queueDeclare(topic.queue, true, false, false, null);
            channel.queueBind(topic.queue, topic.exchange, topic.bindingKey);
            channel.basicQos(connectionString.prefetchCount());

            CountDownLatch stopped = new CountDownLatch(1);
            channel.addShutdownListener(cause -> stopped.countDown());
            channel.basicConsume(topic.queue, false, new DefaultConsumer(channel) {
                @Override
                public void handleDelivery(String tag, Envelope envelope, BasicProperties properties, byte[] body)
                        throws IOException {
                    handle(channel, envelope, properties, body);
                }

                @Override
                public void handleCancel(String tag) {
                    log.warn("队列 {} 已被删除，重新订阅", topic.queue);
                    stopped.countDown();
                }
            });
            stopped.await();
            log.warn("RabbitMQ 队列 {} 的消费中断，准备重连", topic.queue);
        } finally {
            connection.abort();
        }
    }

    private void handle(Channel channel, Envelope envelope, BasicProperties properties, byte[] body)
            throws IOException {
        try {
            RabbitTopic.Message message = topic.fromBody(body);
            for (MessageCallback callback : callbacks) {
                callback.accept(message.key(), message.data());
            }
        } catch (Exception e) {
            log.error("处理队列 {} 的消息失败，转入 {}", topic.queue, RabbitErrors.ERROR_QUEUE, e);
            RabbitErrors.publish(channel, topic.queue, envelope, properties, body, e);
        }
        channel.basicAck(envelope.getDeliveryTag(), false);
    }
}
