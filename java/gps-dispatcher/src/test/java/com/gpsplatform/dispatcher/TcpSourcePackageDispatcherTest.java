package com.gpsplatform.dispatcher;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(30)
class TcpSourcePackageDispatcherTest {

    private static final byte[] PACKET = {0x7E, 1, 2, 0x7E};

    @Test
    void retriesWhenRemoteIsDownAtStartupAndAfterDisconnect() throws Exception {
        int port = freePort();
        try (TcpSourcePackageDispatcher dispatcher = new TcpSourcePackageDispatcher(List.of("127.0.0.1:" + port))) {
            Thread.sleep(500);
            try (ServerSocket server = listen(port)) {
                try (Socket first = server.accept()) {
                    assertArrayEquals(PACKET, receive(dispatcher, first));
                }
                try (Socket second = server.accept()) {
                    assertArrayEquals(PACKET, receive(dispatcher, second));
                }
            }
        }
    }

    @Test
    void appliesFileChangesWithoutRestart(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("remote-servers.json");
        try (ServerSocket a = listen(0); ServerSocket b = listen(0);
                TcpSourcePackageDispatcher dispatcher = new TcpSourcePackageDispatcher(List.of());
                RemoteServersFile ignored = new RemoteServersFile(file, 50, dispatcher::updateServers)) {
            write(file, a.getLocalPort(), 1_000);
            try (Socket fromA = a.accept()) {
                assertArrayEquals(PACKET, receive(dispatcher, fromA));
                write(file, b.getLocalPort(), 2_000);
                try (Socket fromB = b.accept()) {
                    fromA.getInputStream().readAllBytes();
                    assertEquals(-1, fromA.getInputStream().read(), "去掉的远端应被断开");
                    assertArrayEquals(PACKET, receive(dispatcher, fromB));
                }
            }
        }
    }

    private static byte[] receive(TcpSourcePackageDispatcher dispatcher, Socket socket) throws Exception {
        // accept 返回时客户端一侧可能还没有处理完连接成功事件，所以重复发送直到收到。
        while (socket.getInputStream().available() == 0) {
            dispatcher.send(PACKET);
            Thread.sleep(50);
        }
        return socket.getInputStream().readNBytes(PACKET.length);
    }

    private static void write(Path file, int port, long modified) throws IOException {
        Path temp = file.resolveSibling("tmp");
        Files.writeString(temp, "{\"RemoteServerOptions\":{\"RemoteServers\":[\"127.0.0.1:%d\"]}}".formatted(port),
                StandardCharsets.UTF_8);
        Files.setLastModifiedTime(temp, java.nio.file.attribute.FileTime.fromMillis(modified));
        Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    private static ServerSocket listen(int port) throws IOException {
        ServerSocket server = new ServerSocket();
        server.setReuseAddress(true);
        server.bind(new java.net.InetSocketAddress(InetAddress.getLoopbackAddress(), port));
        return server;
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = listen(0)) {
            return socket.getLocalPort();
        }
    }
}
