package com.gpsplatform.jt808.gateway;

import com.gpsplatform.dispatcher.RemoteServersFile;
import com.gpsplatform.dispatcher.TcpSourcePackageDispatcher;
import com.gpsplatform.jt808.gateway.message.JT808MessageHandler;
import com.gpsplatform.jt808.gateway.metrics.GatewayMetrics;
import com.gpsplatform.jt808.gateway.session.TcpSessionManager;
import com.gpsplatform.jt808.gateway.session.UdpSessionManager;
import com.gpsplatform.jt808.protocol.JT808ReplyFactory;
import com.gpsplatform.pubsub.JT808Producer;
import com.gpsplatform.pubsub.JT808SessionPublisher;
import com.gpsplatform.pubsub.kafka.JT808MsgIdProducer;
import com.gpsplatform.pubsub.kafka.KafkaClients;
import com.gpsplatform.pubsub.kafka.KafkaSessionPublisher;
import java.nio.file.Path;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
public class GatewayConfiguration {

    private static final long REMOTE_SERVERS_CHECK_MS = 5_000;

    private final GatewayMetrics tcpMetrics = new GatewayMetrics();
    private final GatewayMetrics udpMetrics = new GatewayMetrics();

    @Bean
    JT808Producer msgIdProducer(@Value("${gps.kafka.bootstrap-servers}") String bootstrapServers) {
        return new JT808MsgIdProducer(KafkaClients.producerConfig(bootstrapServers));
    }

    @Bean
    JT808SessionPublisher sessionPublisher(@Value("${gps.kafka.bootstrap-servers}") String bootstrapServers) {
        return new KafkaSessionPublisher(KafkaClients.producerConfig(bootstrapServers));
    }

    @Bean
    TcpSourcePackageDispatcher sourcePackageDispatcher(
            @Value("${gps.dispatcher.remote-servers:}") List<String> remoteServers) {
        return new TcpSourcePackageDispatcher(remoteServers);
    }

    @Bean
    RemoteServersFile remoteServersFile(@Value("${gps.dispatcher.remote-servers-file}") Path file,
            TcpSourcePackageDispatcher dispatcher) {
        return new RemoteServersFile(file, REMOTE_SERVERS_CHECK_MS, dispatcher::updateServers);
    }

    @Bean
    TcpSessionManager tcpSessionManager(JT808SessionPublisher publisher) {
        return new TcpSessionManager(publisher);
    }

    @Bean
    UdpSessionManager udpSessionManager(JT808SessionPublisher publisher) {
        return new UdpSessionManager(publisher);
    }

    /** TCP 与 UDP 共用一个平台流水号。 */
    @Bean
    JT808MessageHandler messageHandler(JT808Producer producer) {
        return new JT808MessageHandler(producer, new JT808ReplyFactory());
    }

    @Bean
    GatewayMetrics tcpMetrics() {
        return tcpMetrics;
    }

    @Bean
    GatewayMetrics udpMetrics() {
        return udpMetrics;
    }

    @Scheduled(cron = "0 0 0 * * *")
    void resetDailyMetrics() {
        tcpMetrics.reset();
        udpMetrics.reset();
    }
}
