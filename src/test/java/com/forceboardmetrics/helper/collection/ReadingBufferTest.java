package com.forceboardmetrics.helper.collection;

import static org.junit.jupiter.api.Assertions.*;

import com.forceboardmetrics.helper.boards.api.BoardReading;
import org.junit.jupiter.api.Test;

class ReadingBufferTest {

    @Test
    void bufferStartsEmpty() {
        ReadingBuffer buffer = new ReadingBuffer(10);
        assertEquals(0, buffer.size());
        assertTrue(buffer.isEmpty());
    }

    @Test
    void addsAndDrainsReadings() {
        ReadingBuffer buffer = new ReadingBuffer(10);
        BoardReading reading1 = new BoardReading(0, 100, 200, 300, 400);
        BoardReading reading2 = new BoardReading(1, 110, 210, 310, 410);

        buffer.add(TimestampedReading.now(reading1));
        buffer.add(TimestampedReading.now(reading2));

        assertEquals(2, buffer.size());

        var drained = buffer.drain();
        assertEquals(2, drained.size());
        assertEquals(0, buffer.size());
        assertTrue(buffer.isEmpty());
    }

    @Test
    void discardOldestWhenFull() {
        ReadingBuffer buffer = new ReadingBuffer(3);
        for (int i = 0; i < 5; i++) {
            buffer.add(TimestampedReading.now(new BoardReading(i, i, i, i, i)));
        }

        // Buffer capacity is 3, so oldest 2 should be discarded
        assertEquals(3, buffer.size());

        var drained = buffer.drain();
        assertEquals(3, drained.size());
        // Should have the last 3: indices 2, 3, 4
        assertEquals(2, drained.get(0).reading().sequence());
        assertEquals(3, drained.get(1).reading().sequence());
        assertEquals(4, drained.get(2).reading().sequence());
    }

    @Test
    void drainClearsBuffer() {
        ReadingBuffer buffer = new ReadingBuffer(10);
        buffer.add(TimestampedReading.now(new BoardReading(0, 100, 200, 300, 400)));
        buffer.add(TimestampedReading.now(new BoardReading(1, 110, 210, 310, 410)));

        buffer.drain();
        assertTrue(buffer.isEmpty());
    }
}
