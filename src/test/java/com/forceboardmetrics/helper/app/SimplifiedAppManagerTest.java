package com.forceboardmetrics.helper.app;

import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.boards.fake.FakeBoard;
import java.io.IOException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimplifiedAppManagerTest {

    @Test
    void testStatusJsonFormat() throws IOException {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration, 9099);

        app.startCollecting();
        String status = app.getStatusJson();

        assertTrue(status.contains("\"connected\":"));
        assertTrue(status.contains("\"collecting\":"));
        assertTrue(status.contains("\"readingCount\":"));
        assertTrue(status.contains("\"board\":"));

        app.stopCollecting();
    }

    @Test
    void testReadingJsonFormat() throws IOException, InterruptedException {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration, 9099);

        app.startCollecting();

        // Emit a reading
        board.emit(500, 500, 500, 500);
        Thread.sleep(50);

        String readings = app.getReadingsJson();

        // Should have a single reading object (not an array)
        assertTrue(readings.contains("\"reading\":{"));
        assertTrue(readings.contains("\"timestampMillis\":"));
        assertTrue(readings.contains("\"topLeftKg\":"));
        assertTrue(readings.contains("\"topRightKg\":"));
        assertTrue(readings.contains("\"bottomLeftKg\":"));
        assertTrue(readings.contains("\"bottomRightKg\":"));
        assertTrue(readings.contains("\"totalWeightKg\":"));

        // Should be valid JSON structure
        assertTrue(readings.endsWith("}"));

        app.stopCollecting();
    }

    @Test
    void testNullReadingWhenNoneReceived() throws IOException {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration, 9099);

        app.startCollecting();
        
        // Don't emit any readings, should return null
        String readings = app.getReadingsJson();
        
        assertTrue(readings.contains("\"reading\":null"));

        app.stopCollecting();
    }

    @Test
    void testAppLifecycle() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration);

        // Start and verify states
        assertFalse(app.isCollecting());

        app.startCollecting();
        assertTrue(app.isCollecting());

        // Emit some readings
        board.emit(400, 400, 400, 400);
        Thread.sleep(50);

        // Verify we collected something
        assertTrue(app.getCollector().getReadingCount() > 0);

        // Stop
        app.stopCollecting();
        assertFalse(app.isCollecting());
    }

    @Test
    void testSimulationStreamingKgValues() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration);

        app.startCollecting();
        board.startRealisticSimulation();

        // Let it simulate for 200ms
        Thread.sleep(200);

        board.stopRealisticSimulation();

        // Get the latest reading
        String readings = app.getReadingsJson();

        // Should have a reading object
        assertTrue(readings.contains("\"reading\":{"));
        
        // Should have collected multiple readings
        assertTrue(app.getCollector().getReadingCount() > 0);

        app.stopCollecting();
    }
}
