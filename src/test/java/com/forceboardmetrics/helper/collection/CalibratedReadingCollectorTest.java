package com.forceboardmetrics.helper.collection;

import com.forceboardmetrics.helper.boards.api.SensorReadingKg;
import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.boards.fake.FakeBoard;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalibratedReadingCollectorTest {

    @Test
    void testCalibratedReadingsAreInKg() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration, 100);

        // Emit a known sensor value and verify calibration
        // 500 raw ≈ 500 * (60/1023) ≈ 29.3 kg
        board.emit(500, 500, 500, 500);

        Thread.sleep(50);

        List<SensorReadingKg> readings = collector.drain();

        assertEquals(1, readings.size());
        SensorReadingKg reading = readings.get(0);

        // Each sensor should be ~29.3 kg
        double expectedKg = 500 * (60.0 / 1023.0);
        assertEquals(expectedKg, reading.topLeftKg(), 0.1);
        assertEquals(expectedKg, reading.topRightKg(), 0.1);
        assertEquals(expectedKg, reading.bottomLeftKg(), 0.1);
        assertEquals(expectedKg, reading.bottomRightKg(), 0.1);

        // Total should be 4 times that
        assertEquals(expectedKg * 4, reading.totalWeightKg(), 0.1);

        board.disconnect();
    }

    @Test
    void testUnbalancedLoad() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration, 100);

        // Emit unbalanced load: left side heavier than right
        board.emit(600, 200, 600, 200);

        Thread.sleep(50);

        List<SensorReadingKg> readings = collector.drain();

        assertEquals(1, readings.size());
        SensorReadingKg reading = readings.get(0);

        // Left side should be heavier
        double leftKg = 600 * (60.0 / 1023.0);
        double rightKg = 200 * (60.0 / 1023.0);

        assertEquals(leftKg, reading.topLeftKg(), 0.1);
        assertEquals(rightKg, reading.topRightKg(), 0.1);
        assertEquals(leftKg, reading.bottomLeftKg(), 0.1);
        assertEquals(rightKg, reading.bottomRightKg(), 0.1);

        // Total
        assertEquals(leftKg * 2 + rightKg * 2, reading.totalWeightKg(), 0.1);

        board.disconnect();
    }

    @Test
    void testRealisticSimulation() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration, 1000);

        // Start realistic simulation
        board.startRealisticSimulation();

        // Collect for 500ms
        Thread.sleep(500);

        // Stop and drain
        board.stopRealisticSimulation();
        List<SensorReadingKg> readings = collector.drain();

        // Should have collected multiple readings (~50 at 10ms intervals)
        assertFalse(readings.isEmpty());

        // All readings should have reasonable weight
        for (SensorReadingKg reading : readings) {
            assertTrue(reading.isReasonableWeight(),
                    "Weight out of bounds: " + reading.totalWeightKg() + " kg");
            // Realistic human weight: typically 50-150 kg
            assertTrue(reading.totalWeightKg() > 25 && reading.totalWeightKg() < 160,
                    "Unrealistic weight: " + reading.totalWeightKg() + " kg");
        }

        board.disconnect();
    }

    @Test
    void testZeroWeight() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration, 100);

        // Emit zero reading (no weight)
        board.emit(0, 0, 0, 0);

        Thread.sleep(50);

        List<SensorReadingKg> readings = collector.drain();

        assertEquals(1, readings.size());
        SensorReadingKg reading = readings.get(0);

        assertEquals(0.0, reading.topLeftKg(), 0.001);
        assertEquals(0.0, reading.topRightKg(), 0.001);
        assertEquals(0.0, reading.bottomLeftKg(), 0.001);
        assertEquals(0.0, reading.bottomRightKg(), 0.001);
        assertEquals(0.0, reading.totalWeightKg(), 0.001);

        board.disconnect();
    }

    @Test
    void testMaxWeight() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration, 100);

        // Emit max sensor value
        board.emit(1023, 1023, 1023, 1023);

        Thread.sleep(50);

        List<SensorReadingKg> readings = collector.drain();

        assertEquals(1, readings.size());
        SensorReadingKg reading = readings.get(0);

        // Each sensor should be ~60 kg
        assertEquals(60.0, reading.topLeftKg(), 0.1);
        assertEquals(60.0, reading.topRightKg(), 0.1);
        assertEquals(60.0, reading.bottomLeftKg(), 0.1);
        assertEquals(60.0, reading.bottomRightKg(), 0.1);

        // Total should be 240 kg (4 * 60)
        assertEquals(240.0, reading.totalWeightKg(), 0.1);

        board.disconnect();
    }
}
