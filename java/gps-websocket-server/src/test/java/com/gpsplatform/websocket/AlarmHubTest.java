package com.gpsplatform.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gpsplatform.pubsub.JT808Consumer;
import com.gpsplatform.websocket.hub.AlarmHub;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AlarmHubTest {

    private static final String RS = "\u001e";
    private static final String HANDSHAKE = "{\"protocol\":\"json\",\"version\":1}" + RS;

    @LocalServerPort
    private int port;
    @Autowired
    private AlarmHub hub;
    @MockitoBean
    private JT808Consumer consumer;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    private final class Client implements WebSocket.Listener {

        private final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        private final StringBuilder buffer = new StringBuilder();
        private final WebSocket socket;

        Client(String query) {
            socket = http.newWebSocketBuilder()
                    .buildAsync(URI.create("ws://127.0.0.1:" + port + "/alarmHub" + query), this).join();
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            int end;
            while ((end = buffer.indexOf(RS)) >= 0) {
                messages.add(buffer.substring(0, end));
                buffer.delete(0, end + 1);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            messages.add("closed " + statusCode);
            return null;
        }

        Client send(String text) {
            socket.sendText(text, true).join();
            return this;
        }

        String next() throws InterruptedException {
            return messages.poll(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void negotiatesConnectsAndBroadcastsToEveryClient() throws Exception {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri("/alarmhub/negotiate?access_token=a"))
                .header("Origin", "http://example.com").POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
        JsonNode body = mapper.readTree(response.body());
        assertThat(body.at("/availableTransports/0/transport").asText()).isEqualTo("WebSockets");
        assertThat(response.headers().firstValue("Access-Control-Allow-Origin")).contains("http://example.com");

        String query = "?access_token=a&id=" + body.get("connectionId").asText();
        Client sender = new Client(query).send(HANDSHAKE);
        Client other = new Client("?access_token=a").send(HANDSHAKE);
        assertThat(sender.next()).isEqualTo("{}");
        assertThat(other.next()).isEqualTo("{}");

        sender.send("{\"type\":1,\"invocationId\":\"1\",\"target\":\"sendmessage\",\"arguments\":[\"你好\"]}" + RS);
        String expected = "{\"type\":1,\"target\":\"ReceiveMessage\",\"arguments\":[\"你好\"]}";
        assertThat(other.next()).isEqualTo(expected);
        assertThat(sender.next()).isEqualTo(expected);
        assertThat(sender.next()).isEqualTo("{\"type\":3,\"invocationId\":\"1\",\"result\":null}");

        hub.broadcast("ReceiveMessage", "512", "超速");
        assertThat(other.next()).isEqualTo("{\"type\":1,\"target\":\"ReceiveMessage\",\"arguments\":[\"512\",\"超速\"]}");
        assertThatThrownBy(() -> new Client(query)).isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(WebSocketHandshakeException.class);
    }

    @Test
    void invalidMessageClosesOnlyThatConnection() throws Exception {
        Client bad = new Client("?access_token=a").send(HANDSHAKE);
        Client good = new Client("?access_token=a").send(HANDSHAKE);
        bad.next();
        good.next();
        bad.send("{oops" + RS);
        assertThat(bad.next()).isEqualTo("{\"type\":7,\"error\":\"Connection closed with an error.\"}");
        assertThat(bad.next()).isEqualTo("closed 1000");
        hub.broadcast("ReceiveMessage", "still here");
        assertThat(good.next()).contains("still here");
    }

    @Test
    void requiresAccessTokenExceptForTheDemoPages() throws Exception {
        assertThat(get("/alarmHub").statusCode()).isEqualTo(401);
        assertThat(get("/alarmHub?access_token=").statusCode()).isEqualTo(401);
        for (String path : new String[] {
                "/alarm.html", "/index_vue.html", "/js/alarm.js", "/lib/signalr.min.js", "/webjars/vue/2.7.16/dist/vue.min.js"}) {
            assertThat(get(path).statusCode()).as(path).isEqualTo(200);
        }
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
}
