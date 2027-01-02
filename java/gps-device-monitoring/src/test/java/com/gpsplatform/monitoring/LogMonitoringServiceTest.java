package com.gpsplatform.monitoring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gpsplatform.pubsub.JT808Consumer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class LogMonitoringServiceTest {

    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");

    @TempDir
    private Path directory;
    private final Clock clock = mock(Clock.class);
    private final JT808Consumer consumer = mock(JT808Consumer.class);
    private JT808Consumer.MessageCallback callback;
    private LogMonitoringService service;
    private Path file;
    private int revision;

    @BeforeEach
    void setUp() {
        file = directory.resolve("LogMonitioringOptions.json");
        when(clock.instant()).thenReturn(START);
        service = new LogMonitoringService(consumer, file, clock);
        ArgumentCaptor<JT808Consumer.MessageCallback> captor =
                ArgumentCaptor.forClass(JT808Consumer.MessageCallback.class);
        verify(consumer).onMessage(captor.capture());
        callback = captor.getValue();
    }

    private void write(String data, boolean status) throws Exception {
        Files.writeString(file, """
                {"LogMonitioringOptions": {
                  "Data": "%s", // 注释
                  "MonitoringTime": 2,
                  "MonitoringStatus": %s}}""".formatted(data, status));
        Files.setLastModifiedTime(file, FileTime.from(START.plusSeconds(++revision)));
        service.refresh();
    }

    @Test
    void logsOnlySelectedDevicesAndFollowsTheFile(CapturedOutput output) throws Exception {
        service.start();
        callback.accept("1", new byte[] {0x01});
        write("1,2", false);
        callback.accept("1", new byte[] {0x02});
        write("1,2", true);
        callback.accept("2", new byte[] {0x7E, (byte) 0xAB});
        callback.accept("3", new byte[] {0x03});
        write("all", true);
        callback.accept("3", new byte[] {0x04});
        assertThat(output).contains("2,7EAB", "3,04").doesNotContain("1,01", "1,02", "3,03");
    }

    @Test
    void stopsWhenTimeIsUpAndWritesTheFileBack(CapturedOutput output) throws Exception {
        write("all", true);
        callback.accept("1", new byte[] {0x01});
        when(clock.instant()).thenReturn(START.plusSeconds(7199));
        service.refresh();
        assertThat(Files.readString(file)).contains("true");
        when(clock.instant()).thenReturn(START.plusSeconds(7200));
        service.refresh();
        assertThat(Files.readString(file).replaceAll("\\s", "")).isEqualTo(
                "{\"LogMonitioringOptions\":{\"Data\":\"all\",\"MonitoringTime\":2,\"MonitoringStatus\":false}}");
        callback.accept("1", new byte[] {0x02});
        assertThat(output).contains("1,01").doesNotContain("1,02");
    }

    @Test
    void keepsPreviousOptionsWhenTheFileIsBroken(CapturedOutput output) throws Exception {
        write("all", true);
        Files.writeString(file, "{");
        service.refresh();
        callback.accept("1", new byte[] {0x05});
        assertThat(output).contains("1,05");
    }
}
