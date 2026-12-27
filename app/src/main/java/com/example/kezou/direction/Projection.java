package com.example.kezou.direction;

public class Projection {

    private static final double CENTRAL_LONGITUDE = 112.45;
    private static final double CENTRAL_LATITUDE = 34.62;
    private static final double RADIUS = 6378137.0;

    private static double mercatorY(double latitude) {
        double rad = Math.toRadians(latitude);

        return RADIUS * Math.log(
                Math.tan(Math.PI / 4 + rad / 2)
        );
    }

    public static double[] project(double latitude, double longitude) {
        if (!Double.isFinite(latitude)
                || !Double.isFinite(longitude)
                || latitude <= -90 || latitude >= 90
                || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Invalid coordinates");
        }

        double deltaLongitude =
                (longitude - CENTRAL_LONGITUDE + 540) % 360 - 180;

        double x = RADIUS * Math.toRadians(deltaLongitude);
        double y = mercatorY(latitude) - mercatorY(CENTRAL_LATITUDE);

        return new double[]{x, y};
    }

    public static double getAzimuth(
            double fromLatitude,
            double fromLongitude,
            double toLatitude,
            double toLongitude) {

        double[] from = project(fromLatitude, fromLongitude);
        double[] to = project(toLatitude, toLongitude);

        double dx = to[0] - from[0];
        double dy = to[1] - from[1];

        if (dx == 0 && dy == 0) {
            throw new IllegalArgumentException("Identical coordinates");
        }

        double azimuth = Math.toDegrees(Math.atan2(dx, dy));

        return (azimuth + 360) % 360;
    }

    public static double getRelativeAzimuth(
            double azimuth, double heading) {

        return ((azimuth - heading + 180) % 360 + 360) % 360;
    }
}