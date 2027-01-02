package com.gpsplatform.websocket;

import com.gpsplatform.websocket.hub.AlarmHub;
import com.gpsplatform.websocket.hub.HubHttpHandler;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;
import org.springframework.web.socket.server.support.WebSocketHttpRequestHandler;
import org.springframework.web.util.pattern.PathPatternParser;

@Configuration
public class WebConfiguration {

    private static final String HUB_PATH = "/alarmHub";

    @Bean
    WebSocketHttpRequestHandler webSocketHandler(AlarmHub hub) {
        return new WebSocketHttpRequestHandler(hub);
    }

    @Bean
    SimpleUrlHandlerMapping hubMapping(HubHttpHandler handler) {
        // SignalR 的路由不区分大小写。
        PathPatternParser parser = new PathPatternParser();
        parser.setCaseSensitive(false);
        SimpleUrlHandlerMapping mapping = new SimpleUrlHandlerMapping();
        mapping.setPatternParser(parser);
        mapping.setUrlMap(Map.of(HUB_PATH, handler, HUB_PATH + "/negotiate", handler));
        mapping.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return mapping;
    }

    /** Tomcat 会为每个连接按这个大小预先分配缓冲区，不宜设得过大。 */
    @Bean
    ServletServerContainerFactoryBean webSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(AlarmHub.MAX_MESSAGE_LENGTH);
        container.setMaxBinaryMessageBufferSize(AlarmHub.MAX_MESSAGE_LENGTH);
        return container;
    }

    @Bean
    FilterRegistrationBean<AccessTokenFilter> accessTokenFilter() {
        FilterRegistrationBean<AccessTokenFilter> registration = new FilterRegistrationBean<>(new AccessTokenFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    /**
     * 允许跨域携带凭据。SignalR 的浏览器客户端默认带凭据，此时浏览器不接受通配的 *，所以回显请求的 Origin。
     */
    @Bean
    FilterRegistrationBean<CorsFilter> corsFilter(
            @Value("${gps.websocket.allowed-origins:*}") List<String> allowedOrigins) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOriginPatterns(allowedOrigins);
        cors.addAllowedMethod(CorsConfiguration.ALL);
        cors.addAllowedHeader(CorsConfiguration.ALL);
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        FilterRegistrationBean<CorsFilter> registration = new FilterRegistrationBean<>(new CorsFilter(source));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        return registration;
    }
}
