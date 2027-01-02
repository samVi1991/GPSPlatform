package com.gpsplatform.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GeoServiceTest {

    private final GeoService service = new GeoService();

    @Test
    void calculatesMileage() {
        // 经线上相差 1 度约 111.19 公里。
        assertEquals(111.19 * 1.03, service.getDisBetweenTwoPoint(116, 39, 116, 40), 1e-9);
        // 北京到上海直线约 1067 公里。
        assertEquals(1067 * 1.03, service.getDisBetweenTwoPoint(116.4074, 39.9042, 121.4737, 31.2304), 3);
        assertEquals(0, service.getDisBetweenTwoPoint(116, 39, 116, 39));
    }

    @Test
    void returnsZeroWithoutPosition() {
        assertEquals(0, service.getDisBetweenTwoPoint(0, 39, 116, 40));
        assertEquals(0, service.getDisBetweenTwoPoint(116, 39, 116, 0));
    }
}
