package com.gpsplatform.jt808.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gpsplatform.jt808.protocol.JT808Codec;
import com.gpsplatform.jt808.protocol.JT808MsgId;
import com.gpsplatform.pubsub.JT808Producer;
import com.gpsplatform.pubsub.JT808PubSubConstants;
import com.gpsplatform.pubsub.JT808SessionPublisher;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** 启动完整网关，用真实的 TCP、UDP、HTTP 客户端访问；只把 Kafka 换成内存队列。 */
@SpringBootTest(properties = {
        "gps.kafka.bootstrap-servers=127.0.0.1:1",
        "gps.dispatcher.remote-servers=",
        "gps.dispatcher.remote-servers-file=target/none.json",
        "spring.main.allow-bean-definition-overriding=true"})
@Timeout(30)
class GatewayIntegrationTest {

    private record Published(String key, String value) {}

    private static final BlockingQueue<Published> MESSAGES = new LinkedBlockingQueue<>();
    private static final BlockingQueue<Published> SESSIONS = new LinkedBlockingQueue<>();
    private static final byte[] DOWNLINK = {0x7E, 0x01, 0x7E};

    @Autowired
    private JT808Properties properties;
    private final ObjectMapper mapper = new ObjectMapper();

    @TestConfiguration
    static class InMemoryKafka {

        @Bean
        @Primary
        JT808Producer msgIdProducer() {
            return new JT808Producer() {
                @Override
                public String topicName() {
                    return JT808PubSubConstants.JT808_TOPIC;
                }

                @Override
                public void produce(String key, String terminalNo, byte[] data) {
                    MESSAGES.add(new Published(key, terminalNo));
                }

                @Override
                public void close() {}
            };
        }

        @Bean
        @Primary
        JT808SessionPublisher sessionPublisher() {
            return (topic, value) -> SESSIONS.add(new Published(topic, value));
        }
    }

    @DynamicPropertySource
    static void ports(DynamicPropertyRegistry registry) {
        for (String name : List.of("tcp", "udp", "web-api")) {
            registry.add("jt808." + name + "-port", GatewayIntegrationTest::freePort);
        }
    }

    @BeforeEach
    void clear() {
        MESSAGES.clear();
        SESSIONS.clear();
    }

    @Test
    void tcpTerminalGoesOnlineReceivesDownlinkAndGoesOffline() throws Exception {
        String phone = "13800000001";
        try (Socket socket = new Socket("127.0.0.1", properties.tcpPort())) {
            socket.getOutputStream().write(uplink(JT808MsgId.LOCATION_REPORT, phone, 7));
            assertReply(readFrame(socket), 7, JT808MsgId.LOCATION_REPORT);
            assertThat(next(MESSAGES)).isEqualTo(new Published("512", phone));
            assertThat(next(SESSIONS)).isEqualTo(new Published(JT808PubSubConstants.SESSION_ONLINE, phone));

            assertThat(send("Tcp", phone).get("Data").asBoolean()).isTrue();
            assertThat(socket.getInputStream().readNBytes(DOWNLINK.length)).isEqualTo(DOWNLINK);

            api("/Tcp/Session/RemoveByTerminalPhoneNo", phone);
            assertThat(socket.getInputStream().read()).isEqualTo(-1);
        }
        assertThat(next(SESSIONS)).isEqualTo(new Published(JT808PubSubConstants.SESSION_OFFLINE, phone));
        assertThat(send("Tcp", phone).get("Message").asText()).isEqualTo("offline");
    }

    @Test
    void oneConnectionCarryingTwoTerminalsGoesOfflineTogether() throws Exception {
        try (Socket socket = new Socket("127.0.0.1", properties.tcpPort())) {
            socket.getOutputStream().write(uplink(JT808MsgId.HEARTBEAT, "13800000011", 1));
            readFrame(socket);
            socket.getOutputStream().write(uplink(JT808MsgId.HEARTBEAT, "13800000012", 2));
            readFrame(socket);
            assertThat(send("Tcp", "13800000011").get("Message").asText())
                    .isEqualTo("not support transmit data send.");
            next(SESSIONS);
            next(SESSIONS);
        }
        Published offline = next(SESSIONS);
        assertThat(offline.key()).isEqualTo(JT808PubSubConstants.SESSION_OFFLINE);
        assertThat(offline.value().split(",")).containsExactlyInAnyOrder("13800000011", "13800000012");
    }

    @Test
    void transmitAddressIsReceivedButNotAnswered() throws Exception {
        try (Socket socket = new Socket("127.0.0.1", properties.tcpPort())) {
            String address = "{\"host\":\"127.0.0.1\",\"port\":" + socket.getLocalPort() + "}";
            assertThat(api("/Tcp/Transmit/Add", address).get("Data").asBoolean()).isTrue();
            socket.getOutputStream().write(uplink(JT808MsgId.LOCATION_REPORT, "13800000021", 1));
            assertThat(next(MESSAGES).key()).isEqualTo("512");

            assertThat(api("/Tcp/Transmit/Remove", address).get("Data").asBoolean()).isTrue();
            socket.getOutputStream().write(uplink(JT808MsgId.LOCATION_REPORT, "13800000021", 2));
            assertReply(readFrame(socket), 2, JT808MsgId.LOCATION_REPORT);
        }
    }

    @Test
    void udpDownlinkFollowsTheTerminalsLatestAddress() throws Exception {
        String phone = "13800000031";
        try (DatagramSocket first = udpClient(); DatagramSocket second = udpClient()) {
            for (DatagramSocket client : List.of(first, second)) {
                byte[] data = uplink(JT808MsgId.HEARTBEAT, phone, 1);
                client.send(new DatagramPacket(data, data.length));
                assertReply(receive(client), 1, JT808MsgId.HEARTBEAT);
                assertThat(next(SESSIONS)).isEqualTo(new Published(JT808PubSubConstants.SESSION_ONLINE, phone));
            }
            send("Udp", phone);
            assertThat(receive(second)).isEqualTo(DOWNLINK);

            api("/Udp/Session/RemoveByTerminalPhoneNo", phone);
            byte[] data = uplink(JT808MsgId.HEARTBEAT, phone, 2);
            first.send(new DatagramPacket(data, data.length));
            assertReply(receive(first), 2, JT808MsgId.HEARTBEAT);
        }
    }

    @Test
    void invalidJsonReturns500InBody() throws Exception {
        assertThat(api("/Tcp/UnificationSend", "{").get("Code").asInt()).isEqualTo(500);
    }

    private static byte[] uplink(int msgId, String phone, int serialNo) {
        return JT808Codec.encode(msgId, phone, serialNo, new byte[0]);
    }

    private static void assertReply(byte[] frame, int serialNo, int msgId) {
        var reply = JT808Codec.decode(frame);
        assertThat(reply.header().msgId()).isEqualTo(JT808MsgId.PLATFORM_GENERAL_REPLY);
        assertThat(reply.body()).containsExactly(
                serialNo >> 8, serialNo & 0xFF, msgId >> 8, msgId & 0xFF, 0);
    }

    private static byte[] readFrame(Socket socket) throws IOException {
        byte[] buffer = new byte[64];
        int length = 0;
        do {
            buffer[length++] = (byte) socket.getInputStream().read();
        } while (length == 1 || buffer[length - 1] != JT808Codec.FLAG);
        return Arrays.copyOf(buffer, length);
    }

    private DatagramSocket udpClient() throws IOException {
        DatagramSocket socket = new DatagramSocket();
        socket.connect(InetAddress.getByName("127.0.0.1"), properties.udpPort());
        socket.setSoTimeout(5_000);
        return socket;
    }

    private static byte[] receive(DatagramSocket socket) throws IOException {
        DatagramPacket packet = new DatagramPacket(new byte[64], 64);
        socket.receive(packet);
        return Arrays.copyOf(packet.getData(), packet.getLength());
    }

    private static Published next(BlockingQueue<Published> queue) throws InterruptedException {
        Published value = queue.poll(5, TimeUnit.SECONDS);
        assertThat(value).isNotNull();
        return value;
    }

    private JsonNode send(String protocol, String phone) throws Exception {
        return api("/" + protocol + "/UnificationSend", "{\"TerminalPhoneNo\":\"%s\",\"Data\":\"%s\"}"
                .formatted(phone, Base64.getEncoder().encodeToString(DOWNLINK)));
    }

    private JsonNode api(String path, String body) throws Exception {
        URI uri = URI.create("http://127.0.0.1:" + properties.webApiPort() + "/jt808api" + path);
        try (HttpClient client = HttpClient.newHttpClient()) {
            return mapper.readTree(client.send(
                    HttpRequest.newBuilder(uri).POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                    HttpResponse.BodyHandlers.ofByteArray()).body());
        }
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
