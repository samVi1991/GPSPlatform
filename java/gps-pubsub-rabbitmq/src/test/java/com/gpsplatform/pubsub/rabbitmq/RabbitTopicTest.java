package com.gpsplatform.pubsub.rabbitmq;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.rabbitmq.client.Address;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 期望值取自 C# 端（EasyNetQ 3.3.0）实际发到 RabbitMQ 的消息。 */
class RabbitTopicTest {

    private static final byte[] DATA = {1, 2, (byte) 0xFE};

    @Test
    void locationReportMatchesEasyNetQ() throws Exception {
        RabbitTopic topic = RabbitTopic.LOCATION_REPORT;
        assertEquals("\"AQL+\"", new String(topic.encode("ignored", DATA), StandardCharsets.UTF_8));
        assertEquals("System.Byte[], System.Private.CoreLib", topic.properties().getType());
        assertNull(topic.properties().getDeliveryMode());

        RabbitTopic.Message message = topic.fromBody("\"AQL+\"".getBytes(StandardCharsets.UTF_8));
        assertEquals("512fanout", message.key());
        assertArrayEquals(DATA, message.data());
    }

    @Test
    void unificationSendMatchesEasyNetQ() throws Exception {
        RabbitTopic topic = RabbitTopic.UNIFICATION_SEND;
        String type = "GPS.JT808PubSubToRabbitMQ.JT808RabbitMQMessage.JT808_UnificationSend_Message, "
                + "GPS.JT808PubSubToRabbitMQ";
        String json = "{\"Key\":\"013812345678\",\"Data\":\"AQL+\"}";
        assertEquals(json, new String(topic.encode("013812345678", DATA), StandardCharsets.UTF_8));
        assertEquals(type, topic.exchange);
        assertEquals(type + "_UnificationSend", topic.queue);
        assertEquals(type, topic.properties().getType());
        assertEquals(2, topic.properties().getDeliveryMode());

        RabbitTopic.Message message = topic.fromBody(json.getBytes(StandardCharsets.UTF_8));
        assertEquals("013812345678", message.key());
        assertArrayEquals(DATA, message.data());
    }

    @Test
    void parsesEasyNetQConnectionString() {
        RabbitConnectionString parsed = RabbitConnectionString.parse(
                "Host=10.0.0.1:5673, 10.0.0.2;port=5674;virtualHost=gps;username=u;password=p=;prefetchcount=7;product=x");
        assertEquals(List.of(new Address("10.0.0.1", 5673), new Address("10.0.0.2", 5674)), parsed.addresses());
        assertEquals("gps", parsed.factory().getVirtualHost());
        assertEquals("u", parsed.factory().getUsername());
        assertEquals("p=", parsed.factory().getPassword());
        assertEquals(7, parsed.prefetchCount());
        assertEquals(50, RabbitConnectionString.parse("host=localhost").prefetchCount());
        assertThrows(IllegalArgumentException.class, () -> RabbitConnectionString.parse("username=guest"));
    }
}
