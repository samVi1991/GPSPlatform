package com.gpsplatform.coordinates;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Wgs2MarsServiceTest {

    @Test
    void testWgs2MarsAndRoundTrip() {
        Wgs2MarsService service = new Wgs2MarsService();
        double lat = 22.518108;
        double lng = 113.911468;

        Wgs2MarsService.GeoPoint mars = service.wgs2Mars(lat, lng);
        assertTrue(mars.converted());
        assertNotEquals(lat, mars.lat());
        assertNotEquals(lng, mars.lng());

        Wgs2MarsService.GeoPoint back = service.mars2Wgs(mars.lat(), mars.lng());
        assertTrue(back.converted());
        assertEquals(lat, back.lat(), 0.001);
        assertEquals(lng, back.lng(), 0.001);
    }

    @Test
    void testOutOfChinaReturnsOriginal() {
        Wgs2MarsService service = new Wgs2MarsService();
        Wgs2MarsService.GeoPoint point = service.wgs2Mars(37.7749, -122.4194);
        assertFalse(point.converted());
        assertEquals(37.7749, point.lat());
        assertEquals(-122.4194, point.lng());
    }
}
