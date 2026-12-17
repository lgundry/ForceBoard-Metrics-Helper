package com.forceboardmetrics.helper.boards.api;

/**
 * Raw, uncalibrated sensor values from the four corner sensors. Calibration and derived
 * values belong to the processing layer. Sequence is {@link #NO_SEQUENCE} when the
 * hardware provides none.
 */
public record BoardReading(
        long sequence,
        int topLeft,
        int topRight,
        int bottomLeft,
        int bottomRight) {

    public static final long NO_SEQUENCE = -1;
}
