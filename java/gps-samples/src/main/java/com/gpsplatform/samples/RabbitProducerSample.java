package com.gpsplatform.samples;

import com.gpsplatform.jt808.protocol.JT808MsgId;
import com.gpsplatform.pubsub.JT808Producer;
import com.gpsplatform.pubsub.rabbitmq.RabbitProducer;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 每隔 5 秒向 RabbitMQ 发送一条 0x0200 报文和一条统一下发消息。 */
@Configuration
@EnableScheduling
@Profile("rabbit-producer")
class RabbitProducerSample {

    private static final Logger log = LoggerFactory.getLogger(RabbitProducerSample.class);
    private static final String DEVICE = "013510260001";
    private static final byte[] LOCATION_REPORT = HexFormat.of().parseHex(
            "7E0200006D0135102600012A98000000000008000101579"
            + "95C06CA26AC0272000001481807221600100104000080731001632A02000030011756020A00533106"
            + "01CC002493169741" + "01CC002493140347" + "01CC00263913BB47" + "01CC00249316984A"
            + "01CC00263912544A" + "01CC00249312674F" + "57080000000000000000627E");

    private final String connectionString;
    private final AtomicInteger count = new AtomicInteger();

    RabbitProducerSample(@Value("${gps.rabbitmq.connection-string}") String connectionString) {
        this.connectionString = connectionString;
    }

    @Bean
    JT808Producer locationProducer() {
        return RabbitProducer.locationReport(connectionString);
    }

    @Bean
    JT808Producer unificationSendProducer() {
        return RabbitProducer.unificationSend(connectionString);
    }

    @Scheduled(fixedRate = 5_000)
    void send() {
        locationProducer().produce(JT808MsgId.toKey(JT808MsgId.LOCATION_REPORT), DEVICE, LOCATION_REPORT);
        unificationSendProducer().produce(DEVICE, DEVICE, LOCATION_REPORT);
        log.info("已发送 {}", count.incrementAndGet());
    }
}
