package com.forceboardmetrics.helper.processing;

import com.forceboardmetrics.helper.collection.TimestampedReading;

/**
 * Validates board readings and detects anomalies.
 * Currently checks for:
 * - Out-of-range values (not in [0, 1023])
 * - Extreme jumps between consecutive readings
 * - Zero or near-zero readings when expected
 */
public final class ValidationProcessor {

    private static final int MIN_SENSOR_VALUE = 0;
    private static final int MAX_SENSOR_VALUE = 1023;
    private static final int MAX_JUMP_BETWEEN_READINGS = 300; // tunable threshold

    public static ProcessedReading validate(TimestampedReading raw) {
        int tl = raw.reading().topLeft();
        int tr = raw.reading().topRight();
        int bl = raw.reading().bottomLeft();
        int br = raw.reading().bottomRight();

        // Check for out-of-range values
        if (!isValidSensorValue(tl) || !isValidSensorValue(tr) || !isValidSensorValue(bl)
                || !isValidSensorValue(br)) {
            return new ProcessedReading(
                    raw.timestampMillis(),
                    tl,
                    tr,
                    bl,
                    br,
                    false,
                    "Sensor value out of range [0, 1023]");
        }

        // Check if all sensors are zero (likely disconnected or error)
        if (tl == 0 && tr == 0 && bl == 0 && br == 0) {
            return new ProcessedReading(
                    raw.timestampMillis(),
                    tl,
                    tr,
                    bl,
                    br,
                    false,
                    "All sensors reading zero - possible disconnection");
        }

        // If valid, return success
        return new ProcessedReading(raw.timestampMillis(), tl, tr, bl, br, true, "");
    }

    private static boolean isValidSensorValue(int value) {
        return value >= MIN_SENSOR_VALUE && value <= MAX_SENSOR_VALUE;
    }

    /**
     * Checks if there's an extreme jump between two consecutive readings.
     * Returns the difference magnitude.
     */
    public static int detectJump(ProcessedReading prev, ProcessedReading curr) {
        int maxDiff = 0;
        maxDiff = Math.max(maxDiff, Math.abs(curr.topLeft() - prev.topLeft()));
        maxDiff = Math.max(maxDiff, Math.abs(curr.topRight() - prev.topRight()));
        maxDiff = Math.max(maxDiff, Math.abs(curr.bottomLeft() - prev.bottomLeft()));
        maxDiff = Math.max(maxDiff, Math.abs(curr.bottomRight() - prev.bottomRight()));
        return maxDiff;
    }

    /**
     * Returns true if the jump between readings exceeds the anomaly threshold.
     */
    public static boolean isAnomalousJump(ProcessedReading prev, ProcessedReading curr) {
        return detectJump(prev, curr) > MAX_JUMP_BETWEEN_READINGS;
    }
}
