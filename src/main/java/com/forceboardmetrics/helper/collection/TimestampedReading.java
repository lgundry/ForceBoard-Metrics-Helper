package com.forceboardmetrics.helper.collection;

import com.forceboardmetrics.helper.boards.api.BoardReading;

/**
 * A board reading with its collection timestamp. The timestamp is the wall-clock time when
 * the reading was received, not the hardware sequence number.
 */
public record TimestampedReading(long timestampMillis, BoardReading reading) {

    public static TimestampedReading now(BoardReading reading) {
        return new TimestampedReading(System.currentTimeMillis(), reading);
    }
}
