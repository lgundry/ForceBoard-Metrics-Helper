package com.forceboardmetrics.helper.collection;

import com.forceboardmetrics.helper.boards.api.Board;
import com.forceboardmetrics.helper.boards.api.BoardReading;
import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.boards.api.SensorReadingKg;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Collects raw board readings, converts them to kg using calibration, and buffers them.
 * This is the simplified MVP pipeline: Board → Raw Reading → Calibration → kg Reading
 */
public final class CalibratedReadingCollector {

    private final Board board;
    private final BoardCalibration calibration;
    private final List<SensorReadingKg> buffer;
    private final int bufferCapacity;
    private final AtomicLong readingCount = new AtomicLong(0);
    private volatile long lastReceptionTimeMillis;

    public CalibratedReadingCollector(Board board, BoardCalibration calibration, int bufferCapacity) {
        this.board = board;
        this.calibration = calibration;
        this.bufferCapacity = bufferCapacity;
        this.buffer = new ArrayList<>(bufferCapacity);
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

        synchronized (buffer) {
            if (buffer.size() >= bufferCapacity) {
                buffer.remove(0);
            }
            buffer.add(calibrated);
        }

        readingCount.incrementAndGet();
        lastReceptionTimeMillis = System.currentTimeMillis();
    }

    /**
     * Returns all buffered readings and clears the buffer.
     */
    public List<SensorReadingKg> drain() {
        synchronized (buffer) {
            List<SensorReadingKg> copy = new ArrayList<>(buffer);
            buffer.clear();
            return copy;
        }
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
     * Returns the number of readings currently buffered.
     */
    public int getBufferedCount() {
        synchronized (buffer) {
            return buffer.size();
        }
    }

    /**
     * Returns true if no readings are currently buffered.
     */
    public boolean isBufferEmpty() {
        synchronized (buffer) {
            return buffer.isEmpty();
        }
    }

    /**
     * Stops collection and clears the buffer.
     */
    public void stop() {
        board.setReadingListener(null);
        synchronized (buffer) {
            buffer.clear();
        }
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
