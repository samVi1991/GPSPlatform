package com.gpsplatform.websocket;

import com.gpsplatform.pubsub.JT808Consumer;
import com.gpsplatform.pubsub.kafka.KafkaClients;
import com.gpsplatform.pubsub.kafka.KafkaMessageConsumer;
import com.gpsplatform.websocket.hub.AlarmHub;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class WebSocketServerApplication {

    private static final String GROUP_ID = "JT808_WebSocket";

    public static void main(String[] args) {
        SpringApplication.run(WebSocketServerApplication.class, args);
    }

    @Bean
    JT808Consumer pushConsumer(@Value("${gps.kafka.bootstrap-servers}") String bootstrapServers) {
        return KafkaMessageConsumer.unificationPushToWebSocket(
                KafkaClients.consumerConfig(bootstrapServers, GROUP_ID));
    }

    /** 把消息队列里的推送广播给所有已连接的客户端：ReceiveMessage(key, text)。 */
    @Bean
    ApplicationRunner startPushing(JT808Consumer consumer, AlarmHub hub) {
        return args -> {
            consumer.onMessage((key, data) ->
                    hub.broadcast("ReceiveMessage", key, new String(data, StandardCharsets.UTF_8)));
            consumer.subscribe();
        };
    }
}
