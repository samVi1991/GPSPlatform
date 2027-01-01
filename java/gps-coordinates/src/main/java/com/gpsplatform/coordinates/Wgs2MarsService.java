package com.gpsplatform.coordinates;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;

/**
 * WGS84 &lt;-&gt; GCJ-02 (Mars) coordinate transformation service.
 */
public class Wgs2MarsService {

    private static final double[] LX = new double[297000];
    private static final double[] LY = new double[297000];

    static {
        try (InputStream is = Wgs2MarsService.class.getClassLoader().getResourceAsStream("resources.txt")) {
            if (is == null) {
                throw new IllegalStateException("Missing classpath resource: resources.txt");
            }
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                int num = 0;
                String line;
                while ((line = br.readLine()) != null && !line.isEmpty()) {
                    double val = Integer.parseInt(line.trim()) / 100000.0;
                    if (LX[num] == 0.0) {
                        LX[num] = val;
                    } else {
                        LY[num] = val;
                        num++;
                    }
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public record GeoPoint(double lat, double lng, boolean converted) {}

    private int id(int i, int j) {
        return i + 660 * j;
    }

    private static double round6(double value) {
        return BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_EVEN).doubleValue();
    }

    public GeoPoint wgs2Mars(double latWgs, double lngWgs) {
        double num = lngWgs;
        double num2 = latWgs;
        for (int iter = 0; iter < 10; iter++) {
            if (num < 72.0 || num > 137.9 || num2 < 10.0 || num2 > 54.9) {
                return new GeoPoint(latWgs, lngWgs, false);
            }
            int num4 = (int) Math.floor((num - 72.0) * 10.0);
            int num5 = (int) Math.floor((num2 - 10.0) * 10.0);
            double num6 = LX[id(num4, num5)];
            double num7 = LY[id(num4, num5)];
            double num8 = LX[id(num4 + 1, num5)];
            double num9 = LY[id(num4 + 1, num5)];
            double num10 = LX[id(num4 + 1, num5 + 1)];
            double num11 = LY[id(num4 + 1, num5 + 1)];
            double num12 = LX[id(num4, num5 + 1)];
            double num13 = LY[id(num4, num5 + 1)];
            double num14 = (num - 72.0 - 0.1 * num4) * 10.0;
            double num15 = (num2 - 10.0 - 0.1 * num5) * 10.0;
            double num16 = (1.0 - num14) * (1.0 - num15) * num6
                    + num14 * (1.0 - num15) * num8
                    + num14 * num15 * num10
                    + (1.0 - num14) * num15 * num12 - num;
            double num17 = (1.0 - num14) * (1.0 - num15) * num7
                    + num14 * (1.0 - num15) * num9
                    + num14 * num15 * num11
                    + (1.0 - num14) * num15 * num13 - num2;
            num = (num + lngWgs + num16) / 2.0;
            num2 = (num2 + latWgs + num17) / 2.0;
        }
        return new GeoPoint(round6(num2), round6(num), true);
    }

    public GeoPoint mars2Wgs(double latMars, double lngMars) {
        double num = lngMars;
        double num2 = latMars;
        for (int iter = 0; iter < 10; iter++) {
            if (num < 72.0 || num > 137.9 || num2 < 10.0 || num2 > 54.9) {
                return new GeoPoint(latMars, lngMars, false);
            }
            int num4 = (int) Math.floor((num - 72.0) * 10.0);
            int num5 = (int) Math.floor((num2 - 10.0) * 10.0);
            double num6 = LX[id(num4, num5)];
            double num7 = LY[id(num4, num5)];
            double num8 = LX[id(num4 + 1, num5)];
            double num9 = LY[id(num4 + 1, num5)];
            double num10 = LX[id(num4 + 1, num5 + 1)];
            double num11 = LY[id(num4 + 1, num5 + 1)];
            double num12 = LX[id(num4, num5 + 1)];
            double num13 = LY[id(num4, num5 + 1)];
            double num14 = (num - 72.0 - 0.1 * num4) * 10.0;
            double num15 = (num2 - 10.0 - 0.1 * num5) * 10.0;
            double num16 = (1.0 - num14) * (1.0 - num15) * num6
                    + num14 * (1.0 - num15) * num8
                    + num14 * num15 * num10
                    + (1.0 - num14) * num15 * num12 - num;
            double num17 = (1.0 - num14) * (1.0 - num15) * num7
                    + num14 * (1.0 - num15) * num9
                    + num14 * num15 * num11
                    + (1.0 - num14) * num15 * num13 - num2;
            num = (num + lngMars - num16) / 2.0;
            num2 = (num2 + latMars - num17) / 2.0;
        }
        return new GeoPoint(round6(num2), round6(num), true);
    }
}
