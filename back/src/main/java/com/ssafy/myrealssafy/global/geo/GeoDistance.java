package com.ssafy.myrealssafy.global.geo;

public final class GeoDistance {
    public static final double EARTH_RADIUS_METERS = 6_371_000;

    private GeoDistance() {}

    public static double meters(double latitude, double longitude, double targetLatitude, double targetLongitude) {
        double deltaLatitude = Math.toRadians(targetLatitude - latitude);
        double deltaLongitude = Math.toRadians(Math.IEEEremainder(targetLongitude - longitude, 360.0));
        double sinLatitude = Math.sin(deltaLatitude / 2);
        double sinLongitude = Math.sin(deltaLongitude / 2);
        double haversine = sinLatitude * sinLatitude + Math.cos(Math.toRadians(latitude))
                * Math.cos(Math.toRadians(targetLatitude)) * sinLongitude * sinLongitude;
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(Math.max(0, Math.min(1, haversine))));
    }
}
