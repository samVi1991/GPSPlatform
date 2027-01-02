package com.gpsplatform.grpc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gpsplatform.grpc.jwt.JwtService;
import com.gpsplatform.grpc.proto.GenerateTokenRequest;
import com.gpsplatform.grpc.proto.IdentityServer4ServiceGrpcGrpc;
import com.gpsplatform.grpc.proto.IdentityServer4ServiceGrpcGrpc.IdentityServer4ServiceGrpcBlockingStub;
import com.gpsplatform.grpc.proto.JwtResultCode;
import com.gpsplatform.grpc.proto.RefreshTokenReply;
import com.gpsplatform.grpc.proto.RefreshTokenRequest;
import com.gpsplatform.grpc.proto.ResultReply;
import com.gpsplatform.grpc.proto.VerifyTokenReply;
import com.gpsplatform.grpc.proto.VerifyTokenRequest;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "gps.grpc.port=0")
class AuthServerTest {

    private static final String EMAIL = "http://schemas.xmlsoap.org/ws/2005/05/identity/claims/emailaddress";
    /** C# 服务实际签发的 token，2018 年已过期。来自 GPS.IdentityServer4GrpcClient 的测试。 */
    private static final String EXPIRED_CSHARP_TOKEN = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9."
            + "eyJ1c2VybmFtZSI6IjEyMzQ1NiIsInBhc3N3b3JkIjoiMTIzNDU2IiwiZW1haWwiOiIxMjM0NTZAcXEuY29tIiwidXNlcmlkIjoiYWZh"
            + "c2hqa2YiLCJpbnRlcnZhbCI6IjciLCJuYmYiOjE1MzY0OTk1ODAsImV4cCI6MTUzNzEwNDM4MCwiaXNzIjoic21hbGxjaGkiLCJhdWQi"
            + "OiJzbWFsbGNoaSJ9.-uOzW0oYCWl6m5zzHyqUOO9v4FtLwd8brUIpM0w1Dzc";

    @Autowired
    private GrpcServer server;
    private ManagedChannel channel;
    private IdentityServer4ServiceGrpcBlockingStub client;

    @BeforeEach
    void connect() {
        channel = ManagedChannelBuilder.forAddress("127.0.0.1", server.port()).usePlaintext().build();
        client = IdentityServer4ServiceGrpcGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void disconnect() {
        channel.shutdownNow();
    }

    @Test
    void generatedTokenCanBeVerifiedAndRefreshed() {
        String token = client.generateToken(GenerateTokenRequest.newBuilder()
                .putClaims("email", "123456@qq.com").putClaims("userid", "afashjkf").setInterval(3).build()).getToken();
        VerifyTokenReply verified = verify(token);
        assertThat(verified.getResultCode()).isEqualTo(JwtResultCode.Ok);
        assertThat(verified.getClaimsMap())
                .containsEntry(EMAIL, "123456@qq.com").containsEntry("userid", "afashjkf").containsEntry("interval", "3");

        RefreshTokenReply refreshed = client.refreshToken(RefreshTokenRequest.newBuilder().setToken(token).build());
        assertThat(refreshed.getResultCode()).isEqualTo(JwtResultCode.Ok);
        assertThat(verify(refreshed.getToken()).getClaimsMap()).containsEntry(EMAIL, "123456@qq.com");
    }

    @Test
    void expiredTokenSignedByCSharpFailsOnLifetimeNotSignature() {
        VerifyTokenReply reply = verify(EXPIRED_CSHARP_TOKEN);
        assertThat(reply.getResultCode()).isEqualTo(JwtResultCode.Error);
        assertThat(reply.getResultReply().getCode()).isEqualTo(ResultReply.StatusCode.InnerError);
    }

    @Test
    void tokenSignedWithAnotherKeyIsReportedAsInvalidSignature() {
        String forged = new JwtService("2222222222222222", "smallchi", "smallchi").generate(java.util.Map.of(), 1);
        assertThat(verify(forged).getResultCode()).isEqualTo(JwtResultCode.TokenInvalidSignature);
    }

    @Test
    void reservedIntervalClaimIsRejected() {
        GenerateTokenRequest request = GenerateTokenRequest.newBuilder().putClaims("interval", "9").build();
        assertThatThrownBy(() -> client.generateToken(request)).isInstanceOf(StatusRuntimeException.class)
                .hasMessageContaining("UNKNOWN");
    }

    private VerifyTokenReply verify(String token) {
        return client.verifyToken(VerifyTokenRequest.newBuilder().setToken(token).build());
    }
}
