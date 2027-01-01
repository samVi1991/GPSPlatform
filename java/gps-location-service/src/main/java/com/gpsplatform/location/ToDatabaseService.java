package com.gpsplatform.location;

import com.gpsplatform.pubsub.JT808Consumer;
import java.util.HexFormat;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

/** 位置信息入库服务。与 C# 版一样，目前只把报文写入日志，还没有入库。 */
public class ToDatabaseService implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(ToDatabaseService.class);
    private static final HexFormat HEX = HexFormat.of().withUpperCase();

    private final JT808Consumer consumer;
    private volatile boolean running;

    /** @param keyFilter 只处理 key 满足条件的消息 */
    public ToDatabaseService(JT808Consumer consumer, Predicate<String> keyFilter) {
        this.consumer = consumer;
        consumer.onMessage((key, data) -> {
            if (keyFilter.test(key)) {
                save(key, data);
            }
        });
    }

    protected void save(String key, byte[] data) {
        log.info("{},{}", key, HEX.formatHex(data));
    }

    @Override
    public void start() {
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
