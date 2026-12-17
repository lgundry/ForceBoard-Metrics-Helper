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
        assertTrue(status.contains("\"bufferSize\":"));
        assertTrue(status.contains("\"board\":"));

        app.stopCollecting();
    }

    @Test
    void testReadingsJsonFormat() throws IOException, InterruptedException {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration, 9099);

        app.startCollecting();

        // Emit a reading
        board.emit(500, 500, 500, 500);
        Thread.sleep(50);

        String readings = app.getReadingsJson();

        assertTrue(readings.contains("\"readings\":["));
        assertTrue(readings.contains("\"timestampMillis\":"));
        assertTrue(readings.contains("\"topLeftKg\":"));
        assertTrue(readings.contains("\"topRightKg\":"));
        assertTrue(readings.contains("\"bottomLeftKg\":"));
        assertTrue(readings.contains("\"bottomRightKg\":"));
        assertTrue(readings.contains("\"totalWeightKg\":"));

        // Verify it's valid JSON structure (at least has proper brackets)
        assertTrue(readings.endsWith("]}"));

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

        // Get the readings
        String readings = app.getReadingsJson();

        // Should have collected multiple readings
        assertTrue(readings.contains("\"readings\":[{"));
        
        // Extract reading count from JSON response (count commas + 1 or just check for content)
        int readingCount = readings.split("\"timestampMillis\"").length - 1;
        assertTrue(readingCount > 0, "Should have collected readings during simulation");

        app.stopCollecting();
    }
}
