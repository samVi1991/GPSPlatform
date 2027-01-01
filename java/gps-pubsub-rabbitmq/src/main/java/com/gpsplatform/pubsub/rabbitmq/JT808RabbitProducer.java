package com.gpsplatform.pubsub.rabbitmq;

import com.gpsplatform.pubsub.JT808Producer;
import com.gpsplatform.pubsub.JT808PubSubConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.concurrent.CompletableFuture;

public class JT808RabbitProducer implements JT808Producer {

    private static final Logger log = LoggerFactory.getLogger(JT808RabbitProducer.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchange;

    public JT808RabbitProducer(RabbitTemplate rabbitTemplate) {
        this(rabbitTemplate, JT808PubSubConstants.JT808_TOPIC_NAME);
    }

    public JT808RabbitProducer(RabbitTemplate rabbitTemplate, String exchange) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
    }

    @Override
    public String topicName() {
        return exchange;
    }

    @Override
    public CompletableFuture<Void> produceAsync(String msgId, String terminalNo, byte[] data) {
        return CompletableFuture.runAsync(() -> {
            MessageProperties props = new MessageProperties();
            props.setHeader("msgId", msgId);
            props.setHeader("terminalNo", terminalNo);
            rabbitTemplate.send(exchange, msgId, new Message(data, props));
            log.debug("Sent JT808 msgId={} terminalNo={} to RabbitMQ exchange={}", msgId, terminalNo, exchange);
        });
    }
}
