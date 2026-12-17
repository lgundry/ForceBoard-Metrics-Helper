package com.forceboardmetrics.helper.collection;

import com.forceboardmetrics.helper.boards.api.Board;
import com.forceboardmetrics.helper.boards.api.BoardReading;
import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.boards.api.SensorReadingKg;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Collects raw board readings, converts them to kg using calibration.
 * Maintains only the latest reading; designed for live display (60+ Hz polling).
 * No buffering of history - web app controls its own polling rate.
 */
public final class CalibratedReadingCollector {

    private final Board board;
    private final BoardCalibration calibration;
    private final AtomicReference<SensorReadingKg> latestReading = new AtomicReference<>();
    private final AtomicLong readingCount = new AtomicLong(0);
    private volatile long lastReceptionTimeMillis;

    public CalibratedReadingCollector(Board board, BoardCalibration calibration) {
        this.board = board;
        this.calibration = calibration;
        this.lastReceptionTimeMillis = System.currentTimeMillis();

        board.setReadingListener(this::onReading);
    }

    private void onReading(BoardReading reading) {
        double topLeftKg = calibration.convertTopLeftKg(reading.topLeft());
        double topRightKg = calibration.convertTopRightKg(reading.topRight());
        double bottomLeftKg = calibration.convertBottomLeftKg(reading.bottomLeft());
        double bottomRightKg = calibration.convertBottomRightKg(reading.bottomRight());

        SensorReadingKg calibrated = SensorReadingKg.create(
                System.currentTimeMillis(),
                topLeftKg,
                topRightKg,
                bottomLeftKg,
                bottomRightKg);

        latestReading.set(calibrated);
        readingCount.incrementAndGet();
        lastReceptionTimeMillis = System.currentTimeMillis();
    }

    /**
     * Returns the latest reading, or empty if no reading has been received yet.
     */
    public Optional<SensorReadingKg> getLatestReading() {
        return Optional.ofNullable(latestReading.get());
    }

    /**
     * Returns the total number of readings collected since this collector was created.
     */
    public long getReadingCount() {
        return readingCount.get();
    }

    /**
     * Returns the wall-clock time (milliseconds) when the last reading was received.
     */
    public long getLastReceptionTimeMillis() {
        return lastReceptionTimeMillis;
    }

    /**
     * Stops collection.
     */
    public void stop() {
        board.setReadingListener(null);
        latestReading.set(null);
    }

    /**
     * Returns the board instance.
     */
    public Board getBoard() {
        return board;
    }

    /**
     * Returns the calibration instance.
     */
    public BoardCalibration getCalibration() {
        return calibration;
    }
}
