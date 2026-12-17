package com.forceboardmetrics.helper.boards.api;

/**
 * Sensor readings converted to kilograms using board-specific calibration.
 * This is what the web app receives and displays.
 */
public record SensorReadingKg(
        long timestampMillis,
        double topLeftKg,
        double topRightKg,
        double bottomLeftKg,
        double bottomRightKg,
        double totalWeightKg) {

    public static SensorReadingKg create(
            long timestampMillis,
            double topLeftKg,
            double topRightKg,
            double bottomLeftKg,
            double bottomRightKg) {
        double total = topLeftKg + topRightKg + bottomLeftKg + bottomRightKg;
        return new SensorReadingKg(timestampMillis, topLeftKg, topRightKg, bottomLeftKg, bottomRightKg, total);
    }

    /**
     * Returns true if total weight is within reasonable bounds (0 to 200 kg).
     */
    public boolean isReasonableWeight() {
        return totalWeightKg >= 0 && totalWeightKg <= 200;
    }
}
