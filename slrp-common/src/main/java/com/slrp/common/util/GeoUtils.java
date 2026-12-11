package com.slrp.common.util;

/**
 * 地理距离工具（Haversine 公式）。
 * <p>平台不做真实地图与轨迹，仅按用户经纬度与门店经纬度做直线距离估算与排序，精度足够。</p>
 */
public final class GeoUtils {

    private GeoUtils() {
    }

    /** 地球平均半径（公里） */
    private static final double EARTH_RADIUS_KM = 6371.0088;

    /**
     * 计算两点间球面距离。
     *
     * @return 距离（公里），参数非法时返回 -1
     */
    public static double distanceKm(Double lat1, Double lng1, Double lat2, Double lng2) {
        if (lat1 == null || lng1 == null || lat2 == null || lng2 == null) {
            return -1D;
        }
        double radLat1 = Math.toRadians(lat1);
        double radLat2 = Math.toRadians(lat2);
        double deltaLat = Math.toRadians(lat2 - lat1);
        double deltaLng = Math.toRadians(lng2 - lng1);

        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(radLat1) * Math.cos(radLat2)
                * Math.sin(deltaLng / 2) * Math.sin(deltaLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    /**
     * 距离友好展示：小于 1 公里显示米，否则显示公里并保留一位小数。
     */
    public static String formatDistance(double km) {
        if (km < 0) {
            return "未知";
        }
        if (km < 1D) {
            return Math.round(km * 1000) + "m";
        }
        return String.format("%.1fkm", km);
    }
}
