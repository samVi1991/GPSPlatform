package com.gpsplatform.pubsub.rabbitmq;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gpsplatform.pubsub.JT808PubSubConstants;
import com.rabbitmq.client.AMQP.BasicProperties;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

/**
 * 一类消息在 RabbitMQ 上的交换机、队列和消息格式。
 * 名称和格式由 EasyNetQ 3.3.0 生成的结果确定，C# 与 Java 的生产者、消费者可以混用，不要改动。
 */
enum RabbitTopic {

    /** 0x0200 位置信息汇报。消息体是 JSON 字符串形式的 Base64。 */
    LOCATION_REPORT("512", "512", "fanout", "", "512fanout", "", "System.Byte[], System.Private.CoreLib", false) {
        @Override
        Object toBody(String key, byte[] data) {
            return data;
        }

        @Override
        Message fromBody(byte[] body) throws IOException {
            return new Message(queue, JSON.readValue(body, byte[].class));
        }
    },

    /** 统一下发设备消息。交换机、队列以 C# 消息类的全名命名。 */
    UNIFICATION_SEND(JT808PubSubConstants.UNIFICATION_SEND, Names.UNIFICATION_SEND_TYPE, "topic",
            JT808PubSubConstants.UNIFICATION_SEND,
            Names.UNIFICATION_SEND_TYPE + "_" + JT808PubSubConstants.UNIFICATION_SEND, "#",
            Names.UNIFICATION_SEND_TYPE, true) {
        @Override
        Object toBody(String key, byte[] data) {
            return new Message(key, data);
        }

        @Override
        Message fromBody(byte[] body) throws IOException {
            return JSON.readValue(body, Message.class);
        }
    };

    record Message(@JsonProperty("Key") String key, @JsonProperty("Data") byte[] data) {}

    private static final class Names {
        static final String UNIFICATION_SEND_TYPE = "GPS.JT808PubSubToRabbitMQ.JT808RabbitMQMessage."
                + "JT808_UnificationSend_Message, GPS.JT808PubSubToRabbitMQ";
    }

    static final ObjectMapper JSON =
            new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private static final int PERSISTENT = 2;

    final String topicName;
    final String exchange;
    final String exchangeType;
    final String routingKey;
    final String queue;
    final String bindingKey;
    private final String messageType;
    private final boolean persistent;

    RabbitTopic(String topicName, String exchange, String exchangeType, String routingKey, String queue,
            String bindingKey, String messageType, boolean persistent) {
        this.topicName = topicName;
        this.exchange = exchange;
        this.exchangeType = exchangeType;
        this.routingKey = routingKey;
        this.queue = queue;
        this.bindingKey = bindingKey;
        this.messageType = messageType;
        this.persistent = persistent;
    }

    abstract Object toBody(String key, byte[] data);

    abstract Message fromBody(byte[] body) throws IOException;

    byte[] encode(String key, byte[] data) throws IOException {
        return JSON.writeValueAsBytes(toBody(key, data));
    }

    BasicProperties properties() {
        return new BasicProperties.Builder()
                .type(messageType)
                .correlationId(UUID.randomUUID().toString())
                .headers(Map.of())
                .deliveryMode(persistent ? PERSISTENT : null)
                .build();
    }
}
