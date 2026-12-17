package com.menuapp.recommendation;

public final class TravelTime {

    public record Estimate(int walkMinutes, int driveMinutes) {}

    private static final double WALK_ROUTE_FACTOR = 1.25;
    private static final double WALK_METERS_PER_MINUTE = 75.0;
    private static final double DRIVE_ROUTE_FACTOR = 1.4;
    private static final double DRIVE_METERS_PER_MINUTE = 333.0;
    private static final int DRIVE_OVERHEAD_MINUTES = 2;

    private TravelTime() {}

    public static Estimate estimate(double distanceMeters) {
        if (!Double.isFinite(distanceMeters) || distanceMeters < 0)
            throw new IllegalArgumentException("distance must be a non-negative number");
        int walk = Math.max(1, (int) Math.ceil(distanceMeters * WALK_ROUTE_FACTOR / WALK_METERS_PER_MINUTE));
        int drive = (int) Math.ceil(distanceMeters * DRIVE_ROUTE_FACTOR / DRIVE_METERS_PER_MINUTE) + DRIVE_OVERHEAD_MINUTES;
        return new Estimate(walk, drive);
    }
}
