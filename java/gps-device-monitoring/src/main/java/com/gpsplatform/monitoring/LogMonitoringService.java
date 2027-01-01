package com.gpsplatform.monitoring;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gpsplatform.pubsub.JT808Consumer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.scheduling.annotation.Scheduled;

/** 按配置文件把选中设备的原始报文写入日志，到时间后自动关闭并写回配置文件。 */
public class LogMonitoringService implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(LogMonitoringService.class);
    private static final Logger MONITORING_LOG = LoggerFactory.getLogger("LogMonitoringLogger");
    private static final HexFormat HEX = HexFormat.of().withUpperCase();
    private static final String ROOT = "LogMonitioringOptions";

    private final JT808Consumer consumer;
    private final Path optionsFile;
    private final Clock clock;
    private final ObjectMapper mapper = new ObjectMapper().enable(JsonParser.Feature.ALLOW_COMMENTS);

    private LogMonitoringOptions options = new LogMonitoringOptions(null, null, false);
    private FileTime lastModified;
    private Instant deadline;
    private volatile boolean running;

    LogMonitoringService(JT808Consumer consumer, Path optionsFile, Clock clock) {
        this.consumer = consumer;
        this.optionsFile = optionsFile;
        this.clock = clock;
        consumer.onMessage(this::handle);
    }

    private synchronized void handle(String deviceKey, byte[] data) {
        if (!options.monitoringStatus()) {
            return;
        }
        if (deadline == null) {
            deadline = clock.instant().plus(Duration.ofHours(options.monitoringTime()));
        }
        if (options.includes(deviceKey)) {
            MONITORING_LOG.info("{},{}", deviceKey, HEX.formatHex(data));
        }
    }

    @Scheduled(fixedDelay = 5_000, initialDelay = 5_000)
    synchronized void refresh() {
        try {
            reloadIfChanged();
            if (deadline != null && !clock.instant().isBefore(deadline)) {
                log.info("监控到期，自动关闭");
                deadline = null;
                options = options.stopped();
                save();
            }
        } catch (IOException | RuntimeException e) {
            log.error("读写监控配置 {} 失败，保持原有配置", optionsFile, e);
        }
    }

    private void reloadIfChanged() throws IOException {
        if (!Files.exists(optionsFile)) {
            return;
        }
        FileTime modified = Files.getLastModifiedTime(optionsFile);
        if (modified.equals(lastModified)) {
            return;
        }
        JsonNode root = mapper.readTree(Files.readAllBytes(optionsFile)).path(ROOT);
        LogMonitoringOptions loaded = mapper.treeToValue(root, LogMonitoringOptions.class);
        lastModified = modified;
        if (loaded == null) {
            log.warn("监控配置 {} 缺少 {} 节点，保持原有配置", optionsFile, ROOT);
            return;
        }
        options = loaded;
        if (!loaded.monitoringStatus()) {
            // 手动关闭后再开启时重新计时。
            deadline = null;
        }
        log.info("监控配置更新为 {}", options);
    }

    private void save() throws IOException {
        Path directory = optionsFile.toAbsolutePath().getParent();
        Files.createDirectories(directory);
        Files.write(optionsFile,
                mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(Map.of(ROOT, options)));
        lastModified = Files.getLastModifiedTime(optionsFile);
    }

    @Override
    public void start() {
        refresh();
        consumer.subscribe();
        running = true;
    }

    @Override
    public void stop() {
        running = false;
        consumer.close();
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}
