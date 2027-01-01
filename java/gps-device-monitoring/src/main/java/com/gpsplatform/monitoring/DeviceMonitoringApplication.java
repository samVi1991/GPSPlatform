package com.gpsplatform.monitoring;

import com.gpsplatform.pubsub.kafka.KafkaClients;
import com.gpsplatform.pubsub.kafka.KafkaMessageConsumer;
import java.nio.file.Path;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 设备监控（点名）示例：把选中设备的原始报文写入单独的日志。 */
@SpringBootApplication
@EnableScheduling
public class DeviceMonitoringApplication {

    private static final String GROUP_ID = "JT808_Log_Monitoring";

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(DeviceMonitoringApplication.class);
        application.setKeepAlive(true);
        application.run(args);
    }

    @Bean
    LogMonitoringService logMonitoringService(@Value("${gps.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${gps.monitoring.options-file}") Path optionsFile) {
        return new LogMonitoringService(
                KafkaMessageConsumer.deviceMonitoring(KafkaClients.consumerConfig(bootstrapServers, GROUP_ID)),
                optionsFile, Clock.systemUTC());
    }
}
