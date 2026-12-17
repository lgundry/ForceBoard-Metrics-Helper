package com.forceboardmetrics.helper.processing;

import static org.junit.jupiter.api.Assertions.*;

import com.forceboardmetrics.helper.boards.api.BoardReading;
import com.forceboardmetrics.helper.collection.TimestampedReading;
import org.junit.jupiter.api.Test;

class ValidationProcessorTest {

    @Test
    void validReadingPasses() {
        TimestampedReading raw = TimestampedReading.now(new BoardReading(0, 450, 455, 448, 453));
        ProcessedReading processed = ValidationProcessor.validate(raw);

        assertTrue(processed.isValid());
        assertEquals("", processed.getValidationMessage());
        assertEquals(450, processed.topLeft());
        assertEquals(455, processed.topRight());
    }

    @Test
    void outOfRangeValueFails() {
        TimestampedReading raw = TimestampedReading.now(new BoardReading(0, 1500, 455, 448, 453));
        ProcessedReading processed = ValidationProcessor.validate(raw);

        assertFalse(processed.isValid());
        assertTrue(processed.getValidationMessage().contains("out of range"));
    }

    @Test
    void allZerosFails() {
        TimestampedReading raw = TimestampedReading.now(new BoardReading(0, 0, 0, 0, 0));
        ProcessedReading processed = ValidationProcessor.validate(raw);

        assertFalse(processed.isValid());
        assertTrue(processed.getValidationMessage().contains("All sensors reading zero"));
    }

    @Test
    void detectsAnomalousJump() {
        ProcessedReading prev = new ProcessedReading(100, 450, 450, 450, 450, true, "");
        ProcessedReading curr = new ProcessedReading(110, 800, 450, 450, 450, true, "");

        int jump = ValidationProcessor.detectJump(prev, curr);
        assertEquals(350, jump);
        assertTrue(ValidationProcessor.isAnomalousJump(prev, curr));
    }

    @Test
    void smallJumpIsNotAnomalous() {
        ProcessedReading prev = new ProcessedReading(100, 450, 450, 450, 450, true, "");
        ProcessedReading curr = new ProcessedReading(110, 460, 455, 448, 453, true, "");

        assertFalse(ValidationProcessor.isAnomalousJump(prev, curr));
    }

    @Test
    void negativeSensorValueFails() {
        // Can't directly create -1, but test boundary
        TimestampedReading raw = TimestampedReading.now(new BoardReading(0, -1, 450, 450, 450));
        // -1 will be treated as an invalid int outside range
        ProcessedReading processed = ValidationProcessor.validate(raw);
        assertFalse(processed.isValid());
    }
}
