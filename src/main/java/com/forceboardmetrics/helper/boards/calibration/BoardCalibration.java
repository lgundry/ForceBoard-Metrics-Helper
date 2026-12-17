package com.forceboardmetrics.helper.boards.calibration;

/**
 * Board-specific calibration that converts raw sensor values to kilograms.
 * Each board type (Wii Balance, Withings, etc.) needs calibration because
 * sensor responses vary by manufacturing and wear.
 * 
 * This is a simple linear calibration: kg = (sensorValue - offset) * scale
 */
public final class BoardCalibration {

    private final String boardName;
    private final double topLeftScale;
    private final double topRightScale;
    private final double bottomLeftScale;
    private final double bottomRightScale;
    private final double topLeftOffset;
    private final double topRightOffset;
    private final double bottomLeftOffset;
    private final double bottomRightOffset;

    public BoardCalibration(
            String boardName,
            double topLeftScale,
            double topRightScale,
            double bottomLeftScale,
            double bottomRightScale) {
        this(boardName, topLeftScale, topRightScale, bottomLeftScale, bottomRightScale, 0, 0, 0, 0);
    }

    public BoardCalibration(
            String boardName,
            double topLeftScale,
            double topRightScale,
            double bottomLeftScale,
            double bottomRightScale,
            double topLeftOffset,
            double topRightOffset,
            double bottomLeftOffset,
            double bottomRightOffset) {
        this.boardName = boardName;
        this.topLeftScale = topLeftScale;
        this.topRightScale = topRightScale;
        this.bottomLeftScale = bottomLeftScale;
        this.bottomRightScale = bottomRightScale;
        this.topLeftOffset = topLeftOffset;
        this.topRightOffset = topRightOffset;
        this.bottomLeftOffset = bottomLeftOffset;
        this.bottomRightOffset = bottomRightOffset;
    }

    /**
     * Typical Wii Balance Board calibration. Sensor value range 0-1023
     * maps to approximately 0-150 kg per corner.
     */
    public static BoardCalibration wiiBalanceBoard() {
        // Wii Balance Board: 1023 raw ≈ 60 kg per corner at max load
        // So scale = 60 / 1023 ≈ 0.0586 kg per unit
        double scale = 60.0 / 1023.0;
        return new BoardCalibration("Wii Balance Board", scale, scale, scale, scale);
    }

    /**
     * Converts raw sensor values to kilograms.
     */
    public double convertTopLeftKg(int sensorValue) {
        return (sensorValue - topLeftOffset) * topLeftScale;
    }

    public double convertTopRightKg(int sensorValue) {
        return (sensorValue - topRightOffset) * topRightScale;
    }

    public double convertBottomLeftKg(int sensorValue) {
        return (sensorValue - bottomLeftOffset) * bottomLeftScale;
    }

    public double convertBottomRightKg(int sensorValue) {
        return (sensorValue - bottomRightOffset) * bottomRightScale;
    }

    public String getBoardName() {
        return boardName;
    }
}
