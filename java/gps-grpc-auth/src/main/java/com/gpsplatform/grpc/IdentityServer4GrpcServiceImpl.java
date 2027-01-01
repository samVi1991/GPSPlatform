package com.gpsplatform.grpc;

import com.gpsplatform.grpc.proto.*;
import io.grpc.stub.StreamObserver;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class IdentityServer4GrpcServiceImpl extends IdentityServer4ServiceGrpcGrpc.IdentityServer4ServiceGrpcImplBase {

    private static final int DEFAULT_INTERVAL_DAYS = 7;
    private final SecretKey secretKey;

    public IdentityServer4GrpcServiceImpl(String secret) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void generateToken(GenerateTokenRequest request, StreamObserver<GenerateTokenReply> responseObserver) {
        try {
            int days = request.getInterval() > 0 ? request.getInterval() : DEFAULT_INTERVAL_DAYS;
            Instant now = Instant.now();
            String token = Jwts.builder()
                    .claims(request.getClaimsMap())
                    .issuedAt(Date.from(now))
                    .expiration(Date.from(now.plus(days, ChronoUnit.DAYS)))
                    .signWith(secretKey)
                    .compact();

            GenerateTokenReply reply = GenerateTokenReply.newBuilder()
                    .setToken(token)
                    .setResultReply(ResultReply.newBuilder()
                            .setCode(ResultReply.StatusCode.Success)
                            .setMsg("ok")
                            .build())
                    .build();
            responseObserver.onNext(reply);
            responseObserver.onCompleted();
        } catch (Exception ex) {
            responseObserver.onNext(GenerateTokenReply.newBuilder()
                    .setResultReply(ResultReply.newBuilder()
                            .setCode(ResultReply.StatusCode.InnerError)
                            .setMsg(ex.getMessage() == null ? "error" : ex.getMessage())
                            .build())
                    .build());
            responseObserver.onCompleted();
        }
    }

    @Override
    public void verifyToken(VerifyTokenRequest request, StreamObserver<VerifyTokenReply> responseObserver) {
        VerifyTokenReply.Builder builder = VerifyTokenReply.newBuilder();
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(request.getToken())
                    .getPayload();
            Map<String, String> map = new HashMap<>();
            claims.forEach((k, v) -> {
                if (v != null && !"iat".equals(k) && !"exp".equals(k)) {
                    map.put(k, String.valueOf(v));
                }
            });
            builder.putAllClaims(map)
                    .setResultCode(JwtResultCode.Ok)
                    .setResultReply(ResultReply.newBuilder()
                            .setCode(ResultReply.StatusCode.Success)
                            .setMsg("ok")
                            .build());
        } catch (ExpiredJwtException ex) {
            builder.setResultCode(JwtResultCode.TokenExpires)
                    .setResultReply(ResultReply.newBuilder()
                            .setCode(ResultReply.StatusCode.Unauthorized)
                            .setMsg("token expired")
                            .build());
        } catch (SignatureException ex) {
            builder.setResultCode(JwtResultCode.TokenInvalidSignature)
                    .setResultReply(ResultReply.newBuilder()
                            .setCode(ResultReply.StatusCode.Unauthorized)
                            .setMsg("invalid signature")
                            .build());
        } catch (Exception ex) {
            builder.setResultCode(JwtResultCode.Error)
                    .setResultReply(ResultReply.newBuilder()
                            .setCode(ResultReply.StatusCode.Failure)
                            .setMsg(ex.getMessage() == null ? "invalid token" : ex.getMessage())
                            .build());
        }
        responseObserver.onNext(builder.build());
        responseObserver.onCompleted();
    }

    @Override
    public void refreshToken(RefreshTokenRequest request, StreamObserver<RefreshTokenReply> responseObserver) {
        RefreshTokenReply.Builder builder = RefreshTokenReply.newBuilder();
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(request.getToken())
                    .getPayload();
            Map<String, Object> customClaims = new HashMap<>();
            claims.forEach((k, v) -> {
                if (!"iat".equals(k) && !"exp".equals(k)) {
                    customClaims.put(k, v);
                }
            });
            Instant now = Instant.now();
            String newToken = Jwts.builder()
                    .claims(customClaims)
                    .issuedAt(Date.from(now))
                    .expiration(Date.from(now.plus(DEFAULT_INTERVAL_DAYS, ChronoUnit.DAYS)))
                    .signWith(secretKey)
                    .compact();
            builder.setToken(newToken)
                    .setResultCode(JwtResultCode.Ok)
                    .setResultReply(ResultReply.newBuilder()
                            .setCode(ResultReply.StatusCode.Success)
                            .setMsg("ok")
                            .build());
        } catch (ExpiredJwtException ex) {
            builder.setResultCode(JwtResultCode.TokenExpires)
                    .setResultReply(ResultReply.newBuilder()
                            .setCode(ResultReply.StatusCode.Unauthorized)
                            .setMsg("token expired")
                            .build());
        } catch (SignatureException ex) {
            builder.setResultCode(JwtResultCode.TokenInvalidSignature)
                    .setResultReply(ResultReply.newBuilder()
                            .setCode(ResultReply.StatusCode.Unauthorized)
                            .setMsg("invalid signature")
                            .build());
        } catch (Exception ex) {
            builder.setResultCode(JwtResultCode.Error)
                    .setResultReply(ResultReply.newBuilder()
                            .setCode(ResultReply.StatusCode.Failure)
                            .setMsg(ex.getMessage() == null ? "invalid token" : ex.getMessage())
                            .build());
        }
        responseObserver.onNext(builder.build());
        responseObserver.onCompleted();
    }
}
