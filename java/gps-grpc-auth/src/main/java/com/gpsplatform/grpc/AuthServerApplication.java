package com.gpsplatform.grpc;

import com.gpsplatform.grpc.jwt.JwtService;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnableConfigurationProperties(AuthServerApplication.JwtProperties.class)
public class AuthServerApplication {

    /** @param secretKey HS256 密钥，按 UTF-8 编码后至少 16 字节 */
    @ConfigurationProperties("gps.jwt")
    public record JwtProperties(String secretKey, String issuer, String audience) {}

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(AuthServerApplication.class);
        application.setKeepAlive(true);
        application.run(args);
    }

    @Bean
    JwtService jwtService(JwtProperties properties) {
        return new JwtService(properties.secretKey(), properties.issuer(), properties.audience());
    }
}
