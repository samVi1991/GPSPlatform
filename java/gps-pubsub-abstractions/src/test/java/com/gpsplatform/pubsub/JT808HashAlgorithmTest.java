package com.gpsplatform.pubsub;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JT808HashAlgorithmTest {

    @Test
    void testConsistentPartitionRouting() {
        int p1 = JT808HashAlgorithm.partitionFor("013800138000", 16);
        int p2 = JT808HashAlgorithm.partitionFor("013800138000", 16);
        assertEquals(p1, p2);
        assertTrue(p1 >= 0 && p1 < 16);
    }
}
