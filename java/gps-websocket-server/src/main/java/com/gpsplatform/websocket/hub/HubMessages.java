package com.gpsplatform.websocket.hub;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** SignalR JSON 协议的消息。每条消息以 0x1E 结尾。 */
final class HubMessages {

    static final char SEPARATOR = '\u001e';
    static final int INVOCATION = 1;
    static final int STREAM_INVOCATION = 4;
    static final int CLOSE_TYPE = 7;

    static final String HANDSHAKE_OK = "{}" + SEPARATOR;
    static final String PING = "{\"type\":6}" + SEPARATOR;
    static final String CLOSE_WITH_ERROR =
            "{\"type\":7,\"error\":\"Connection closed with an error.\"}" + SEPARATOR;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private HubMessages() {}

    static String handshakeError(String error) {
        return write(MAPPER.createObjectNode().put("error", error));
    }

    static String invocation(String target, String... arguments) {
        ObjectNode message = MAPPER.createObjectNode().put("type", INVOCATION).put("target", target);
        var array = message.putArray("arguments");
        for (String argument : arguments) {
            array.add(argument);
        }
        return write(message);
    }

    static String completion(String invocationId) {
        return write(MAPPER.createObjectNode().put("type", 3).put("invocationId", invocationId).putNull("result"));
    }

    static String completionError(String invocationId, String error) {
        return write(MAPPER.createObjectNode().put("type", 3).put("invocationId", invocationId).put("error", error));
    }

    /** @throws IllegalArgumentException 不是 JSON 对象 */
    static JsonNode parse(String text) {
        try {
            JsonNode json = MAPPER.readTree(text);
            if (json != null && json.isObject()) {
                return json;
            }
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("不是合法的 JSON", e);
        }
        throw new IllegalArgumentException("不是 JSON 对象");
    }

    private static String write(ObjectNode message) {
        try {
            return MAPPER.writeValueAsString(message) + SEPARATOR;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
