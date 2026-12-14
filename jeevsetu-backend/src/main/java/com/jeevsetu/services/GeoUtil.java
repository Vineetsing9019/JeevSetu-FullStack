package com.jeevsetu.services;

// Distance between two places on Earth (Haversine formula), in km. Free: no map API needed.
public class GeoUtil {

    private static final double EARTH_RADIUS_KM = 6371.0;

    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    // A square "box" around a place, used to ask MySQL only for nearby rows (fast, uses the index).
    // 1 degree of latitude is about 111 km. A degree of longitude gets shorter away from the equator,
    // so we divide by cos(latitude). Returns { minLat, maxLat, minLng, maxLng }.
    // The box is a little bigger than the circle, so the exact km is still checked with distanceKm.
    public static double[] box(double lat, double lng, double km) {
        double latDelta = km / 111.0;
        double cos = Math.max(Math.cos(Math.toRadians(lat)), 0.01);   // never divide by 0 near the poles
        double lngDelta = km / (111.0 * cos);
        return new double[] { lat - latDelta, lat + latDelta, lng - lngDelta, lng + lngDelta };
    }

    // 1.234 -> 1.2
    public static double round1(double km) {
        return Math.round(km * 10) / 10.0;
    }

    // distance rounded to 1 decimal, or null when we don't know where the person is
    public static Double distanceOrNull(Double lat1, Double lng1, Double lat2, Double lng2) {
        if (lat1 == null || lng1 == null || lat2 == null || lng2 == null) {
            return null;
        }
        return round1(distanceKm(lat1, lng1, lat2, lng2));
    }
}
