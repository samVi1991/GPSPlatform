package com.gpsplatform.jt808.nettyserver;

import com.gpsplatform.dispatcher.RemoteServersFile;
import com.gpsplatform.dispatcher.TcpSourcePackageDispatcher;
import java.nio.file.Path;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 旧版网关 GPS.JT808NettyServer。只应答和转发源包，不写消息队列；新部署请使用 gps-jt808-gateway。 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class NettyServerApplication {

    private static final long REMOTE_SERVERS_CHECK_MS = 5_000;

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(NettyServerApplication.class);
        application.setKeepAlive(true);
        application.run(args);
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
}
