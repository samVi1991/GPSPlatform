package com.gpsplatform.pubsub;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class JT808PartitionFactoryTest {

    /** 期望值是 C# 网关实际写入 Kafka 的分区。 */
    @ParameterizedTest
    @CsvSource({"13812345678, 5", "85298765432, 2", "13900000001, 4"})
    void picksSamePartitionAsCSharp(String terminalNo, int partition) {
        assertEquals(partition, JT808PartitionFactory.byTerminalNo()
                .createPartition(JT808PubSubConstants.JT808_TOPIC, "512", terminalNo));
    }
}
