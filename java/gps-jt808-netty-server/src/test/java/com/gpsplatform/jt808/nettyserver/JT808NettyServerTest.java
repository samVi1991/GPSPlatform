package com.gpsplatform.jt808.nettyserver;

import static org.assertj.core.api.Assertions.assertThat;

import com.gpsplatform.dispatcher.SourcePackageDispatcher;
import com.gpsplatform.jt808.protocol.JT808Codec;
import com.gpsplatform.jt808.protocol.JT808Message;
import com.gpsplatform.jt808.protocol.JT808MsgId;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class JT808NettyServerTest {

    private static final String PHONE = "13510260001";

    private final List<byte[]> dispatched = new CopyOnWriteArrayList<>();
    private final SessionManager sessions = new SessionManager();
    private JT808NettyServer server;

    @AfterEach
    void stop() {
        server.stop();
    }

    private Socket connect(int idleSeconds, List<String> whiteList, boolean checkWhiteList) throws IOException {
        NettyOptions options = new NettyOptions(
                "127.0.0.1", 0, idleSeconds, 3600, 3600, 65536, whiteList, checkWhiteList);
        SourcePackageDispatcher dispatcher = dispatched::add;
        server = new JT808NettyServer(options, new JT808ServerHandler(options, sessions, dispatcher));
        server.start();
        Socket socket = new Socket("127.0.0.1", server.port());
        socket.setSoTimeout(5_000);
        return socket;
    }

    private static JT808Message exchange(Socket socket, int msgId, byte... body) throws IOException {
        socket.getOutputStream().write(JT808Codec.encode(msgId, PHONE, 7, body));
        return read(socket);
    }

    private static JT808Message read(Socket socket) throws IOException {
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        do {
            int value = socket.getInputStream().read();
            assertThat(value).isNotNegative();
            frame.write(value);
        } while (frame.size() < 2 || frame.toByteArray()[frame.size() - 1] != JT808Codec.FLAG);
        return JT808Codec.decode(frame.toByteArray());
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
            Thread.sleep(50);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    @Test
    void repliesForwardsAndTracksTheSession() throws Exception {
        try (Socket socket = connect(60, List.of(), false)) {
            JT808Message registered = exchange(socket, JT808MsgId.TERMINAL_REGISTER, new byte[37]);
            assertThat(registered.header().msgId()).isEqualTo(JT808MsgId.TERMINAL_REGISTER_REPLY);
            assertThat(new String(registered.body(), 3, registered.body().length - 3)).isEqualTo("J" + PHONE);
            assertThat(sessions.find(PHONE)).isNull();

            JT808Message authenticated = exchange(socket, JT808MsgId.TERMINAL_AUTH, (byte) 'J');
            assertThat(authenticated.body()).containsExactly(0, 7, 1, 2, 0);
            assertThat(sessions.find(PHONE)).isNotNull();

            // 透传消息只转发，不应答；紧接着收到的是心跳的应答。
            socket.getOutputStream().write(JT808Codec.encode(JT808MsgId.UPLINK_PASS_THROUGH, PHONE, 8, new byte[] {1}));
            // 坏报文不影响连接，同样会转发。
            socket.getOutputStream().write(new byte[] {0x7E, 1, 2, 3, 0x7E});
            assertThat(exchange(socket, JT808MsgId.HEARTBEAT).body()).containsExactly(0, 7, 0, 2, 0);
            assertThat(dispatched).hasSize(5);
            assertThat(dispatched.get(3)).containsExactly(0x7E, 1, 2, 3, 0x7E);

            exchange(socket, JT808MsgId.TERMINAL_LOGOUT);
            assertThat(sessions.count()).isZero();
            exchange(socket, JT808MsgId.TERMINAL_AUTH, (byte) 'J');
            assertThat(sessions.count()).isOne();
        }
        await(() -> sessions.count() == 0);
    }

    @Test
    void rejectsAddressesOutsideTheWhiteList() throws Exception {
        try (Socket socket = connect(60, List.of("10.0.0.1"), true)) {
            assertThat(socket.getInputStream().read()).isEqualTo(-1);
        }
    }

    @Test
    void closesIdleConnections() throws Exception {
        try (Socket socket = connect(1, List.of("127.0.0.1"), true)) {
            long start = System.nanoTime();
            assertThat(socket.getInputStream().read()).isEqualTo(-1);
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThan(Duration.ofMillis(800));
        }
    }
}
