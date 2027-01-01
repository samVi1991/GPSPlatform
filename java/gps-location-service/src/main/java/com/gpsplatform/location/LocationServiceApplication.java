package com.gpsplatform.location;

import com.gpsplatform.jt808.protocol.JT808MsgId;
import com.gpsplatform.pubsub.kafka.KafkaClients;
import com.gpsplatform.pubsub.kafka.KafkaMessageConsumer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/** 0x0200 位置信息汇报的消费服务。 */
@SpringBootApplication
public class LocationServiceApplication {

    private static final String GROUP_ID = "JT808_0x0200_ToDatabese";

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(LocationServiceApplication.class);
        application.setKeepAlive(true);
        application.run(args);
    }

    @Bean
    ToDatabaseService toDatabaseService(@Value("${gps.kafka.bootstrap-servers}") String bootstrapServers) {
        // 网关把所有上行消息写在同一个主题里，用 key 区分消息 ID。
        return new ToDatabaseService(
                KafkaMessageConsumer.msgId(KafkaClients.consumerConfig(bootstrapServers, GROUP_ID)),
                JT808MsgId.toKey(JT808MsgId.LOCATION_REPORT)::equals);
    }
}
