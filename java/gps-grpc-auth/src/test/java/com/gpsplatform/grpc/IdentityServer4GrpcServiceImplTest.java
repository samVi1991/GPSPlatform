package com.gpsplatform.grpc;

import com.gpsplatform.grpc.proto.*;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IdentityServer4GrpcServiceImplTest {

    private static final String TEST_SECRET = "gps-platform-jwt-secret-key-32-bytes-minimum!!";

    @Test
    void testGenerateVerifyAndRefreshToken() throws Exception {
        String serverName = InProcessServerBuilder.generateName();
        var server = InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(new IdentityServer4GrpcServiceImpl(TEST_SECRET))
                .build()
                .start();
        var channel = InProcessChannelBuilder.forName(serverName).directExecutor().build();
        try {
            var stub = IdentityServer4ServiceGrpcGrpc.newBlockingStub(channel);

            GenerateTokenReply gen = stub.generateToken(GenerateTokenRequest.newBuilder()
                    .putClaims("userId", "1001")
                    .putClaims("role", "admin")
                    .setInterval(7)
                    .build());
            assertEquals(ResultReply.StatusCode.Success, gen.getResultReply().getCode());
            assertFalse(gen.getToken().isEmpty());

            VerifyTokenReply verify = stub.verifyToken(VerifyTokenRequest.newBuilder()
                    .setToken(gen.getToken())
                    .build());
            assertEquals(JwtResultCode.Ok, verify.getResultCode());
            assertEquals("1001", verify.getClaimsMap().get("userId"));
            assertEquals("admin", verify.getClaimsMap().get("role"));

            RefreshTokenReply refresh = stub.refreshToken(RefreshTokenRequest.newBuilder()
                    .setToken(gen.getToken())
                    .build());
            assertEquals(JwtResultCode.Ok, refresh.getResultCode());
            assertFalse(refresh.getToken().isEmpty());
        } finally {
            channel.shutdownNow();
            server.shutdownNow();
        }
    }
}
