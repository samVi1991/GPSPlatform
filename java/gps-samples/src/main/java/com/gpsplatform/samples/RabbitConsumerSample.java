package com.gpsplatform.samples;

import com.gpsplatform.location.ToDatabaseService;
import com.gpsplatform.pubsub.rabbitmq.RabbitConsumer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** 用 RabbitMQ 代替 Kafka 运行 0x0200 服务和统一下发消息的消费者。 */
@Configuration
@Profile("rabbit-consumer")
class RabbitConsumerSample {

    private final String connectionString;

    RabbitConsumerSample(@Value("${gps.rabbitmq.connection-string}") String connectionString) {
        this.connectionString = connectionString;
    }

    @Bean
    ToDatabaseService locationService() {
        return new ToDatabaseService(RabbitConsumer.locationReport(connectionString), key -> true);
    }

    @Bean
    ToDatabaseService unificationSendService() {
        return new ToDatabaseService(RabbitConsumer.unificationSend(connectionString), key -> true);
    }
}
