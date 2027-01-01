package com.gpsplatform.dispatcher;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 监视转发地址文件，修改后不用重启即可生效。
 *
 * <p>文件格式与 C# 版 appsettings.json 的对应小节相同：
 * {@code {"RemoteServerOptions": {"RemoteServers": ["host:port"]}}}。文件不存在时不做任何事。
 */
public class RemoteServersFile implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(RemoteServersFile.class);

    private final Path file;
    private final Consumer<List<String>> onChange;
    private final ObjectMapper mapper = new ObjectMapper();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("remote-servers-file").factory());
    private FileTime lastModified;

    public RemoteServersFile(Path file, long intervalMillis, Consumer<List<String>> onChange) {
        this.file = file;
        this.onChange = onChange;
        scheduler.scheduleWithFixedDelay(this::check, 0, intervalMillis, TimeUnit.MILLISECONDS);
    }

    @Override
    public void close() {
        scheduler.shutdownNow();
    }

    private void check() {
        try {
            if (!Files.exists(file)) {
                return;
            }
            FileTime modified = Files.getLastModifiedTime(file);
            if (modified.equals(lastModified)) {
                return;
            }
            List<String> servers = new ArrayList<>();
            for (JsonNode server : mapper.readTree(Files.readAllBytes(file)).at("/RemoteServerOptions/RemoteServers")) {
                servers.add(server.asText());
            }
            lastModified = modified;
            log.info("转发地址更新为 {}", servers);
            onChange.accept(servers);
        } catch (IOException | RuntimeException e) {
            log.error("读取转发地址文件 {} 失败，保持原有配置", file, e);
        }
    }
}
