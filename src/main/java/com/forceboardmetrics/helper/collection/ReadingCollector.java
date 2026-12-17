package com.forceboardmetrics.helper.collection;

import com.forceboardmetrics.helper.boards.api.Board;
import com.forceboardmetrics.helper.boards.api.BoardReading;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Collects readings from a board, timestamps them, and buffers them for delivery to clients.
 * Runs asynchronously; readings are accepted in the board's listener callback.
 */
public final class ReadingCollector {

    private final Board board;
    private final ReadingBuffer buffer;
    private final AtomicLong readingCount = new AtomicLong(0);
    private volatile long lastReceptionTimeMillis;

    public ReadingCollector(Board board, int bufferCapacity) {
        this.board = board;
        this.buffer = new ReadingBuffer(bufferCapacity);
        this.lastReceptionTimeMillis = System.currentTimeMillis();

        board.setReadingListener(this::onReading);
    }

    private void onReading(BoardReading reading) {
        TimestampedReading timestamped = TimestampedReading.now(reading);
        buffer.add(timestamped);
        readingCount.incrementAndGet();
        lastReceptionTimeMillis = System.currentTimeMillis();
    }

    /**
     * Returns all buffered readings and clears the buffer.
     */
    public List<TimestampedReading> drain() {
        return buffer.drain();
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
        return buffer.size();
    }

    /**
     * Returns true if no readings are currently buffered.
     */
    public boolean isBufferEmpty() {
        return buffer.isEmpty();
    }

    /**
     * Stops collection and clears the buffer.
     */
    public void stop() {
        board.setReadingListener(null);
        buffer.drain();
    }
}
