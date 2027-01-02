package com.gpsplatform.grpc;

import com.gpsplatform.grpc.jwt.JwtService;
import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.protobuf.services.HealthStatusManager;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

@Component
public class GrpcServer implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(GrpcServer.class);
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 10;

    private final JwtService jwtService;
    private final int port;
    private volatile Server server;

    public GrpcServer(JwtService jwtService, @Value("${gps.grpc.port:15500}") int port) {
        this.jwtService = jwtService;
        this.port = port;
    }

    @Override
    public void start() {
        try {
            server = NettyServerBuilder.forPort(port)
                    .addService(new IdentityServer4ServiceImpl(jwtService))
                    .addService(new HealthStatusManager().getHealthService())
                    .build()
                    .start();
        } catch (IOException e) {
            throw new UncheckedIOException("gRPC 服务无法监听端口 " + port, e);
        }
        log.info("gRPC 服务已启动，端口 {}", server.getPort());
    }

    @Override
    public void stop() {
        try {
            if (!server.shutdown().awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                server.shutdownNow();
            }
        } catch (InterruptedException e) {
            server.shutdownNow();
            Thread.currentThread().interrupt();
        }
        server = null;
    }

    @Override
    public boolean isRunning() {
        return server != null;
    }

    public int port() {
        return server.getPort();
    }
}
