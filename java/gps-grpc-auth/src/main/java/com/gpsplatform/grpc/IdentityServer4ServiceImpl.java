package com.gpsplatform.grpc;

import com.gpsplatform.grpc.jwt.JwtException;
import com.gpsplatform.grpc.jwt.JwtService;
import com.gpsplatform.grpc.proto.GenerateTokenReply;
import com.gpsplatform.grpc.proto.GenerateTokenRequest;
import com.gpsplatform.grpc.proto.IdentityServer4ServiceGrpcGrpc;
import com.gpsplatform.grpc.proto.JwtResultCode;
import com.gpsplatform.grpc.proto.RefreshTokenReply;
import com.gpsplatform.grpc.proto.RefreshTokenRequest;
import com.gpsplatform.grpc.proto.ResultReply;
import com.gpsplatform.grpc.proto.VerifyTokenReply;
import com.gpsplatform.grpc.proto.VerifyTokenRequest;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** token 无效属于正常结果，通过 ResultCode 返回，不会产生 gRPC 错误状态。 */
class IdentityServer4ServiceImpl extends IdentityServer4ServiceGrpcGrpc.IdentityServer4ServiceGrpcImplBase {

    private static final Logger log = LoggerFactory.getLogger(IdentityServer4ServiceImpl.class);

    private final JwtService jwtService;

    IdentityServer4ServiceImpl(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public void generateToken(GenerateTokenRequest request, StreamObserver<GenerateTokenReply> observer) {
        reply(observer, GenerateTokenReply.newBuilder()
                .setToken(jwtService.generate(request.getClaimsMap(), request.getInterval()))
                .setResultReply(result(ResultReply.StatusCode.Success))
                .build());
    }

    @Override
    public void verifyToken(VerifyTokenRequest request, StreamObserver<VerifyTokenReply> observer) {
        VerifyTokenReply.Builder reply = VerifyTokenReply.newBuilder();
        try {
            for (JwtService.Claim claim : jwtService.verify(request.getToken())) {
                // 返回结构是 map，放不下同名的多个值。C# 版在这里报错，但已加入的 claim 仍会返回。
                if (reply.containsClaims(claim.type())) {
                    throw new JwtException(JwtException.Reason.INVALID, "claim 重复: " + claim.type());
                }
                reply.putClaims(claim.type(), claim.text());
            }
            reply.setResultCode(JwtResultCode.Ok).setResultReply(result(ResultReply.StatusCode.Success));
        } catch (JwtException e) {
            log.debug("token 校验不通过: {}", e.getMessage());
            reply.setResultCode(resultCode(e)).setResultReply(result(statusCode(e)));
        }
        reply(observer, reply.build());
    }

    @Override
    public void refreshToken(RefreshTokenRequest request, StreamObserver<RefreshTokenReply> observer) {
        RefreshTokenReply.Builder reply = RefreshTokenReply.newBuilder();
        try {
            reply.setToken(jwtService.refresh(request.getToken()))
                    .setResultCode(JwtResultCode.Ok)
                    .setResultReply(result(ResultReply.StatusCode.Success));
        } catch (JwtException e) {
            log.debug("token 刷新失败: {}", e.getMessage());
            reply.setResultCode(resultCode(e)).setResultReply(result(statusCode(e)));
        }
        reply(observer, reply.build());
    }

    /** 与 C# 版一致：过期的 token 也归为 Error，只有缺少 exp 时才是 TokenExpires。 */
    private static JwtResultCode resultCode(JwtException e) {
        return switch (e.reason()) {
            case INVALID_SIGNATURE -> JwtResultCode.TokenInvalidSignature;
            case NO_EXPIRATION -> JwtResultCode.TokenExpires;
            case INVALID -> JwtResultCode.Error;
        };
    }

    private static ResultReply.StatusCode statusCode(JwtException e) {
        return e.reason() == JwtException.Reason.INVALID
                ? ResultReply.StatusCode.InnerError
                : ResultReply.StatusCode.Success;
    }

    private static ResultReply result(ResultReply.StatusCode code) {
        return ResultReply.newBuilder().setCode(code).build();
    }

    private static <T> void reply(StreamObserver<T> observer, T value) {
        observer.onNext(value);
        observer.onCompleted();
    }
}
