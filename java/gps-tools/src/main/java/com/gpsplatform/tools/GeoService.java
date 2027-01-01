package com.gpsplatform.tools;

/** 地理位置经纬度服务 */
public class GeoService {

    private static final double EARTH_RADIUS_KM = 6371.004;
    /** 直线距离折算成行驶里程的系数 */
    private static final double MILEAGE_FACTOR = 1.03;

    /**
     * 计算两点间的里程，单位公里。任意一个参数为 0 时视为没有定位，返回 0。
     *
     * <p>C# 版计算起点纬度时误用了 prevLng，结果没有意义，这里已修正。
     */
    public double getDisBetweenTwoPoint(double prevLng, double prevLat, double curLng, double curLat) {
        if (prevLng == 0 || prevLat == 0 || curLng == 0 || curLat == 0) {
            return 0;
        }
        double prevLatRadians = Math.toRadians(prevLat);
        double curLatRadians = Math.toRadians(curLat);
        double latSin = Math.sin((prevLatRadians - curLatRadians) / 2);
        double lngSin = Math.sin(Math.toRadians(prevLng - curLng) / 2);
        double distance = 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(
                latSin * latSin + Math.cos(prevLatRadians) * Math.cos(curLatRadians) * lngSin * lngSin));
        return Math.rint(distance * 100) / 100 * MILEAGE_FACTOR;
    }
}
