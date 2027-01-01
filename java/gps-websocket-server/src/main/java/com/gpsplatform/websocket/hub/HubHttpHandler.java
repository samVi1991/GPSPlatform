package com.gpsplatform.websocket.hub;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.HttpRequestHandler;
import org.springframework.web.socket.server.support.WebSocketHttpRequestHandler;

/**
 * SignalR 的 HTTP 入口：协商连接 ID，然后把带有效 ID（或不带 ID）的请求升级为 WebSocket。
 *
 * <p>只提供 WebSockets 传输，不提供 ServerSentEvents 和 LongPolling。
 */
@Component
public class HubHttpHandler implements HttpRequestHandler {

    private static final int CONNECTION_ID_BYTES = 16;
    private static final long NEGOTIATION_TTL_NANOS = TimeUnit.SECONDS.toNanos(60);
    private static final Object TRANSPORTS =
            List.of(Map.of("transport", "WebSockets", "transferFormats", List.of("Text", "Binary")));

    private final WebSocketHttpRequestHandler webSocketHandler;
    private final ObjectMapper mapper;
    private final SecureRandom random = new SecureRandom();
    /** 已协商、尚未建立 WebSocket 的连接 ID 及其协商时间。 */
    private final Map<String, Long> negotiated = new ConcurrentHashMap<>();

    public HubHttpHandler(WebSocketHttpRequestHandler webSocketHandler, ObjectMapper mapper) {
        this.webSocketHandler = webSocketHandler;
        this.mapper = mapper;
    }

    @Override
    public void handleRequest(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (request.getRequestURI().toLowerCase().endsWith("/negotiate")) {
            negotiate(request, response);
        } else {
            connect(request, response);
        }
    }

    @Scheduled(fixedDelay = 15, timeUnit = TimeUnit.SECONDS)
    void removeExpired() {
        long now = System.nanoTime();
        negotiated.values().removeIf(time -> now - time > NEGOTIATION_TTL_NANOS);
    }

    private void negotiate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!"POST".equals(request.getMethod())) {
            text(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "");
            return;
        }
        byte[] bytes = new byte[CONNECTION_ID_BYTES];
        random.nextBytes(bytes);
        String connectionId = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        negotiated.put(connectionId, System.nanoTime());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("connectionId", connectionId);
        body.put("availableTransports", TRANSPORTS);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getOutputStream().write(mapper.writeValueAsBytes(body));
    }

    private void connect(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String id = request.getParameter("id");
        if (id != null && negotiated.remove(id) == null) {
            text(response, HttpServletResponse.SC_NOT_FOUND, "No Connection with that ID");
        } else if ("websocket".equalsIgnoreCase(request.getHeader("Upgrade"))) {
            webSocketHandler.handleRequest(request, response);
        } else {
            text(response, HttpServletResponse.SC_BAD_REQUEST, "Connection ID required");
        }
    }

    private static void text(HttpServletResponse response, int status, String body) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.TEXT_PLAIN_VALUE);
        response.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
    }
}
