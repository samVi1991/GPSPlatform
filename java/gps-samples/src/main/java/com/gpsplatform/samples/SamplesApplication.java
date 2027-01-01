package com.gpsplatform.samples;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 消息队列示例，用第一个参数选择：
 * {@code java -jar gps-samples-1.0.0-SNAPSHOT.jar kafka|rabbit-producer|rabbit-consumer}
 */
@SpringBootApplication
public class SamplesApplication {

    public static void main(String[] args) {
        if (args.length == 0 || args[0].startsWith("-")) {
            System.err.println("用法：java -jar gps-samples-1.0.0-SNAPSHOT.jar kafka|rabbit-producer|rabbit-consumer");
            System.exit(1);
        }
        SpringApplication application = new SpringApplication(SamplesApplication.class);
        application.setAdditionalProfiles(args[0]);
        application.setKeepAlive(true);
        application.run(args);
    }
}
