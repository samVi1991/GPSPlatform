package com.gpsplatform.websocket.hub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

/**
 * 与 SignalR 客户端兼容的集线器，使用 JSON 协议。
 *
 * <p>提供一个方法 {@code SendMessage(message)}：把消息广播给所有客户端的 {@code ReceiveMessage}。
 */
@Component
public class AlarmHub extends AbstractWebSocketHandler {

    /** 客户端单条消息的最大长度 */
    public static final int MAX_MESSAGE_LENGTH = 32 * 1024;

    private static final Logger log = LoggerFactory.getLogger(AlarmHub.class);
    private static final String SEND_MESSAGE = "SendMessage";
    private static final long HANDSHAKE_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(15);
    private static final long KEEP_ALIVE_NANOS = TimeUnit.SECONDS.toNanos(15);

    private final Map<String, HubConnection> connections = new ConcurrentHashMap<>();

    public void broadcast(String target, String... arguments) {
        String message = HubMessages.invocation(target, arguments);
        for (HubConnection connection : connections.values()) {
            if (connection.isHandshaked()) {
                connection.send(message);
            }
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        connections.put(session.getId(), new HubConnection(session));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        connections.remove(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable cause) {
        log.debug("连接异常 {}", session.getRemoteAddress(), cause);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        receive(connections.get(session.getId()), message.getPayload());
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) {
        receive(connections.get(session.getId()), StandardCharsets.UTF_8.decode(message.getPayload()).toString());
    }

    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.SECONDS)
    void checkConnections() {
        for (HubConnection connection : connections.values()) {
            if (!connection.isHandshaked()) {
                if (connection.openNanos() > HANDSHAKE_TIMEOUT_NANOS) {
                    connection.sendAndClose(HubMessages.handshakeError("Handshake was canceled."));
                }
            } else if (connection.idleNanos() > KEEP_ALIVE_NANOS) {
                connection.send(HubMessages.PING);
            }
        }
    }

    /** 一帧可以含多条消息，一条消息也可以拆在多帧里。 */
    private void receive(HubConnection connection, String data) {
        StringBuilder buffer = connection.received;
        buffer.append(data);
        int end;
        while (!connection.isClosing() && (end = buffer.indexOf(String.valueOf(HubMessages.SEPARATOR))) >= 0) {
            String message = buffer.substring(0, end);
            buffer.delete(0, end + 1);
            if (connection.isHandshaked()) {
                handleMessage(connection, message);
            } else {
                handleHandshake(connection, message);
            }
        }
        if (buffer.length() > MAX_MESSAGE_LENGTH) {
            connection.sendAndClose(HubMessages.CLOSE_WITH_ERROR);
        }
    }

    private static void handleHandshake(HubConnection connection, String message) {
        JsonNode protocol;
        JsonNode version;
        try {
            JsonNode handshake = HubMessages.parse(message);
            protocol = handshake.path("protocol");
            version = handshake.path("version");
        } catch (IllegalArgumentException e) {
            protocol = version = MissingNode.getInstance();
        }
        if (!protocol.isTextual() || !version.isInt()) {
            connection.sendAndClose(HubMessages.handshakeError(
                    "An unexpected error occurred during connection handshake."));
        } else if (!protocol.textValue().equals("json")) {
            connection.sendAndClose(HubMessages.handshakeError(
                    "The protocol '%s' is not supported.".formatted(protocol.textValue())));
        } else if (version.intValue() != 1) {
            connection.sendAndClose(HubMessages.handshakeError(
                    "The server does not support version %d of the 'json' protocol.".formatted(version.intValue())));
        } else {
            connection.completeHandshake();
        }
    }

    private void handleMessage(HubConnection connection, String text) {
        try {
            JsonNode message = HubMessages.parse(text);
            if (!message.path("type").isInt()) {
                throw new IllegalArgumentException("缺少 type");
            }
            switch (message.get("type").intValue()) {
                case HubMessages.INVOCATION, HubMessages.STREAM_INVOCATION -> invoke(connection, message);
                case HubMessages.CLOSE_TYPE -> connection.sendAndClose(HubMessages.CLOSE_WITH_ERROR);
                default -> log.trace("忽略消息 {}", text);
            }
        } catch (IllegalArgumentException e) {
            log.debug("无效的消息: {}", text, e);
            connection.sendAndClose(HubMessages.CLOSE_WITH_ERROR);
        }
    }

    private void invoke(HubConnection connection, JsonNode message) {
        if (!message.path("target").isTextual() || !message.path("arguments").isArray()) {
            throw new IllegalArgumentException("缺少 target 或 arguments");
        }
        String target = message.get("target").textValue();
        JsonNode arguments = message.get("arguments");
        String error = null;
        if (!target.equalsIgnoreCase(SEND_MESSAGE)) {
            error = "Failed to invoke '%s' due to an error on the server. HubException: Method does not exist."
                    .formatted(target);
        } else if (arguments.size() != 1 || arguments.get(0).isContainerNode()) {
            error = "Failed to invoke '%s' due to an error on the server.".formatted(target);
        } else if (message.get("type").intValue() == HubMessages.STREAM_INVOCATION) {
            error = "The client attempted to invoke the non-streaming '%s' method with a streaming invocation."
                    .formatted(target);
        } else {
            broadcast("ReceiveMessage", toText(arguments.get(0)));
        }

        // 客户端不需要结果时不带 invocationId。
        String invocationId = message.path("invocationId").textValue();
        if (invocationId != null) {
            connection.send(error == null
                    ? HubMessages.completion(invocationId)
                    : HubMessages.completionError(invocationId, error));
        }
    }

    private static String toText(JsonNode value) {
        if (value.isNull()) {
            return null;
        }
        if (value.isBoolean()) {
            return value.booleanValue() ? "True" : "False";
        }
        return value.asText();
    }
}
