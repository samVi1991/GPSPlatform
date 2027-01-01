package com.gpsplatform.websocket;

import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AlarmWebSocketHandlerTest {

    @Test
    void testBroadcastToConnectedSessions() throws Exception {
        AlarmWebSocketHandler handler = new AlarmWebSocketHandler();
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("s-1");
        when(session.isOpen()).thenReturn(true);

        handler.afterConnectionEstablished(session);
        assertEquals(1, handler.activeSessionCount());

        int sent = handler.broadcast("{\"alarm\":\"overspeed\"}");
        assertEquals(1, sent);
        verify(session).sendMessage(new TextMessage("{\"alarm\":\"overspeed\"}"));
    }
}
