package com.gpsplatform.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.gpsplatform.pubsub.JT808Consumer;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ToDatabaseServiceTest {

    @Test
    void savesOnlyMatchingMessages() throws Exception {
        JT808Consumer consumer = mock(JT808Consumer.class);
        List<String> saved = new ArrayList<>();
        ToDatabaseService service = new ToDatabaseService(consumer, "512"::equals) {
            @Override
            protected void save(String key, byte[] data) {
                saved.add(key + data.length);
            }
        };
        ArgumentCaptor<JT808Consumer.MessageCallback> callback =
                ArgumentCaptor.forClass(JT808Consumer.MessageCallback.class);
        verify(consumer).onMessage(callback.capture());

        service.start();
        verify(consumer).subscribe();
        callback.getValue().accept("512", new byte[3]);
        callback.getValue().accept("2", new byte[4]);
        callback.getValue().accept(null, new byte[5]);
        assertThat(saved).containsExactly("5123");

        service.stop();
        verify(consumer).close();
    }
}
