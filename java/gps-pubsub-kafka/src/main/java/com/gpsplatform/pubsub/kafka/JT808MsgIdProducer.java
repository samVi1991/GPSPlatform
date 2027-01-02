package com.gpsplatform.pubsub.kafka;

import com.gpsplatform.pubsub.JT808PartitionFactory;
import com.gpsplatform.pubsub.JT808Producer;
import com.gpsplatform.pubsub.JT808PubSubConstants;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.CommonClientConfigs;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewPartitions;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.errors.TopicExistsException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 把上行消息写入 jt808 主题，按终端号分区。首次使用前确保主题有足够的分区。 */
public class JT808MsgIdProducer implements JT808Producer {

    private static final Logger log = LoggerFactory.getLogger(JT808MsgIdProducer.class);
    private static final String TOPIC = JT808PubSubConstants.JT808_TOPIC;
    private static final int PARTITIONS = JT808PubSubConstants.JT808_TOPIC_PARTITIONS;
    private static final int ADMIN_TIMEOUT_SECONDS = 10;
    private static final long TOPIC_RETRY_NANOS = TimeUnit.SECONDS.toNanos(30);

    private final Map<String, Object> config;
    private final JT808PartitionFactory partitionFactory;
    private final KafkaSender sender;

    // 以下两个字段只在发送线程上访问。
    private boolean topicReady;
    private long nextTopicCheck = System.nanoTime();

    public JT808MsgIdProducer(Map<String, Object> config) {
        this(config, JT808PartitionFactory.byTerminalNo());
    }

    public JT808MsgIdProducer(Map<String, Object> config, JT808PartitionFactory partitionFactory) {
        this.config = config;
        this.partitionFactory = partitionFactory;
        sender = new KafkaSender(TOPIC, config);
        sender.execute(this::prepareTopic);
    }

    @Override
    public String topicName() {
        return TOPIC;
    }

    @Override
    public void produce(String msgId, String terminalNo, byte[] data) {
        int partition = partitionFactory.createPartition(TOPIC, msgId, terminalNo);
        ProducerRecord<String, byte[]> message = new ProducerRecord<>(TOPIC, partition, msgId, data);
        sender.execute(() -> {
            prepareTopic();
            sender.sendNow(message);
        });
    }

    @Override
    public void close() {
        sender.close();
    }

    private void prepareTopic() {
        if (topicReady || System.nanoTime() - nextTopicCheck < 0) {
            return;
        }
        try (Admin admin = Admin.create(KafkaClients.withDefaults(
                Map.of(CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG, config.get(CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG)),
                Map.of(CommonClientConfigs.REQUEST_TIMEOUT_MS_CONFIG, ADMIN_TIMEOUT_SECONDS * 1_000 / 2,
                        CommonClientConfigs.DEFAULT_API_TIMEOUT_MS_CONFIG, ADMIN_TIMEOUT_SECONDS * 1_000)))) {
            ensurePartitions(admin);
            topicReady = true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException | RuntimeException e) {
            log.error("初始化主题 {} 失败，稍后重试", TOPIC, e);
            nextTopicCheck = System.nanoTime() + TOPIC_RETRY_NANOS;
        }
    }

    private static void ensurePartitions(Admin admin)
            throws InterruptedException, ExecutionException, TimeoutException {
        try {
            admin.createTopics(List.of(new NewTopic(TOPIC, PARTITIONS, (short) 1))).all()
                    .get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return;
        } catch (ExecutionException e) {
            if (!(e.getCause() instanceof TopicExistsException)) {
                throw e;
            }
        }
        int current = admin.describeTopics(List.of(TOPIC)).topicNameValues().get(TOPIC)
                .get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS).partitions().size();
        // 主题可能被别的客户端以默认分区数自动创建；分区只能增加，不能减少。
        if (current < PARTITIONS) {
            admin.createPartitions(Map.of(TOPIC, NewPartitions.increaseTo(PARTITIONS))).all()
                    .get(ADMIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        }
    }
}
