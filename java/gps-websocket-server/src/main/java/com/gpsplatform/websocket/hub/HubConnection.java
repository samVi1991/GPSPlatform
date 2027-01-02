package com.gpsplatform.websocket.hub;

import jakarta.websocket.Session;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.adapter.NativeWebSocketSession;

/**
 * 一个客户端连接的发送端。
 *
 * <p>发送是异步的，调用方（包括消费消息队列的线程）不会被慢客户端拖住。上一帧还没发完时，新消息先积压并在下一帧
 * 合并发出；积压超过上限说明客户端接收太慢，直接断开。
 */
final class HubConnection {

    private static final Logger log = LoggerFactory.getLogger(HubConnection.class);
    private static final int MAX_PENDING_LENGTH = 1024 * 1024;
    private static final long SEND_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(30);

    private final WebSocketSession session;
    private final Session nativeSession;
    private final long openedAt = System.nanoTime();

    // 以下字段由 this 保护。
    private final StringBuilder pending = new StringBuilder();
    private boolean sending;
    private boolean closing;
    private long lastSentAt = openedAt;

    // 以下字段只在接收线程上修改。
    final StringBuilder received = new StringBuilder();
    private volatile boolean handshaked;

    HubConnection(WebSocketSession session) {
        this.session = session;
        this.nativeSession = ((NativeWebSocketSession) session).getNativeSession(Session.class);
        this.nativeSession.getAsyncRemote().setSendTimeout(SEND_TIMEOUT_MS);
    }

    boolean isHandshaked() {
        return handshaked;
    }

    void completeHandshake() {
        send(HubMessages.HANDSHAKE_OK);
        handshaked = true;
    }

    long openNanos() {
        return System.nanoTime() - openedAt;
    }

    synchronized long idleNanos() {
        return System.nanoTime() - lastSentAt;
    }

    synchronized boolean isClosing() {
        return closing;
    }

    void send(String message) {
        boolean overflow;
        synchronized (this) {
            if (closing) {
                return;
            }
            overflow = pending.length() + message.length() > MAX_PENDING_LENGTH;
            if (!overflow) {
                pending.append(message);
                if (sending) {
                    return;
                }
                sending = true;
            }
        }
        if (overflow) {
            log.warn("客户端 {} 接收太慢，断开", session.getRemoteAddress());
            abort();
        } else {
            sendPending();
        }
    }

    /** 发完 message 之后正常关闭连接。 */
    void sendAndClose(String message) {
        send(message);
        boolean idle;
        synchronized (this) {
            closing = true;
            idle = !sending;
        }
        if (idle) {
            close(CloseStatus.NORMAL);
        }
    }

    private void sendPending() {
        String text;
        boolean close;
        synchronized (this) {
            text = pending.toString();
            pending.setLength(0);
            lastSentAt = System.nanoTime();
            if (text.isEmpty()) {
                sending = false;
            }
            close = text.isEmpty() && closing;
        }
        if (close) {
            close(CloseStatus.NORMAL);
        }
        if (text.isEmpty()) {
            return;
        }
        try {
            nativeSession.getAsyncRemote().sendText(text, result -> {
                if (result.isOK()) {
                    sendPending();
                } else {
                    log.debug("发送失败 {}", session.getRemoteAddress(), result.getException());
                    abort();
                }
            });
        } catch (RuntimeException e) {
            log.debug("连接已关闭 {}", session.getRemoteAddress(), e);
            abort();
        }
    }

    private void abort() {
        synchronized (this) {
            closing = true;
            pending.setLength(0);
        }
        close(CloseStatus.SESSION_NOT_RELIABLE);
    }

    private void close(CloseStatus status) {
        try {
            session.close(status);
        } catch (IOException e) {
            log.debug("关闭连接失败", e);
        }
    }
}
