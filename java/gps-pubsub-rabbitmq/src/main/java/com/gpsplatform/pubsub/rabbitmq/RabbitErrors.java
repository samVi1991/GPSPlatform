package com.gpsplatform.pubsub.rabbitmq;

import com.rabbitmq.client.AMQP.BasicProperties;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Envelope;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** 处理失败的消息按 EasyNetQ 的格式存入错误队列，可以用 EasyNetQ.Hosepipe 等工具查看和重发。 */
final class RabbitErrors {

    static final String ERROR_QUEUE = "EasyNetQ_Default_Error_Queue";
    private static final String ERROR_TYPE = "EasyNetQ.SystemMessages.Error, EasyNetQ";

    private RabbitErrors() {}

    static void publish(Channel channel, String queue, Envelope envelope, BasicProperties properties, byte[] body,
            Exception error) throws IOException {
        String exchange = "ErrorExchange_" + envelope.getRoutingKey();
        channel.queueDeclare(ERROR_QUEUE, true, false, false, null);
        channel.exchangeDeclare(exchange, "direct", true);
        channel.queueBind(ERROR_QUEUE, exchange, envelope.getRoutingKey());

        Map<String, Object> message = new LinkedHashMap<>();
        message.put("RoutingKey", envelope.getRoutingKey());
        message.put("Exchange", envelope.getExchange());
        message.put("Queue", queue);
        message.put("Exception", stackTrace(error));
        message.put("Message", new String(body, StandardCharsets.UTF_8));
        message.put("DateTime", Instant.now().toString());
        message.put("BasicProperties", describe(properties));
        channel.basicPublish(exchange, envelope.getRoutingKey(),
                new BasicProperties.Builder().type(ERROR_TYPE).deliveryMode(2).build(),
                RabbitTopic.JSON.writeValueAsBytes(message));
    }

    /** ShutdownSignalException 常被包在没有消息的 IOException 里。 */
    static String describe(Throwable error) {
        return error.getMessage() == null && error.getCause() != null ? describe(error.getCause()) : error.toString();
    }

    private static String stackTrace(Exception error) {
        StringWriter text = new StringWriter();
        error.printStackTrace(new PrintWriter(text));
        return text.toString();
    }

    private static Map<String, Object> describe(BasicProperties properties) {
        Map<String, Object> result = new LinkedHashMap<>();
        put(result, "ContentType", properties.getContentType(), null);
        put(result, "ContentEncoding", properties.getContentEncoding(), null);
        Map<String, Object> headers = null;
        if (properties.getHeaders() != null) {
            headers = new LinkedHashMap<>();
            for (Map.Entry<String, Object> header : properties.getHeaders().entrySet()) {
                headers.put(header.getKey(), String.valueOf(header.getValue()));
            }
        }
        put(result, "Headers", headers, Map.of());
        put(result, "DeliveryMode", properties.getDeliveryMode(), 0);
        put(result, "Priority", properties.getPriority(), 0);
        put(result, "CorrelationId", properties.getCorrelationId(), null);
        put(result, "ReplyTo", properties.getReplyTo(), null);
        put(result, "Expiration", properties.getExpiration(), null);
        put(result, "MessageId", properties.getMessageId(), null);
        put(result, "Timestamp",
                properties.getTimestamp() == null ? null : properties.getTimestamp().getTime() / 1_000, 0);
        put(result, "Type", properties.getType(), null);
        put(result, "UserId", properties.getUserId(), null);
        put(result, "AppId", properties.getAppId(), null);
        put(result, "ClusterId", properties.getClusterId(), null);
        return result;
    }

    private static void put(Map<String, Object> target, String name, Object value, Object defaultValue) {
        target.put(name, value == null ? defaultValue : value);
        target.put(name + "Present", value != null);
    }
}
