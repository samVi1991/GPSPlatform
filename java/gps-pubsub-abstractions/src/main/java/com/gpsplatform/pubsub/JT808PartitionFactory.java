package com.gpsplatform.pubsub;

/** 分区策略：可以只按设备终端号，也可以按消息 ID + 设备终端号。 */
@FunctionalInterface
public interface JT808PartitionFactory {

    int createPartition(String topicName, String msgId, String terminalNo);

    /** 默认策略：按设备终端号分区，保证同一终端的消息有序。 */
    static JT808PartitionFactory byTerminalNo() {
        return (topicName, msgId, terminalNo) -> (int) (JT808HashAlgorithm.hash(
                JT808HashAlgorithm.computeMd5(terminalNo), 2) % JT808PubSubConstants.JT808_TOPIC_PARTITIONS);
    }
}
