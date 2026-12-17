package com.forceboardmetrics.helper.collection;

import com.forceboardmetrics.helper.boards.api.SensorReadingKg;
import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.boards.fake.FakeBoard;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalibratedReadingCollectorTest {

    @Test
    void testLatestReadingIsInKg() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration);

        // Emit a known sensor value and verify calibration
        // 500 raw ≈ 500 * (60/1023) ≈ 29.3 kg
        board.emit(500, 500, 500, 500);

        Thread.sleep(50);

        Optional<SensorReadingKg> reading = collector.getLatestReading();

        assertTrue(reading.isPresent());
        SensorReadingKg r = reading.get();

        // Each sensor should be ~29.3 kg
        double expectedKg = 500 * (60.0 / 1023.0);
        assertEquals(expectedKg, r.topLeftKg(), 0.1);
        assertEquals(expectedKg, r.topRightKg(), 0.1);
        assertEquals(expectedKg, r.bottomLeftKg(), 0.1);
        assertEquals(expectedKg, r.bottomRightKg(), 0.1);

        // Total should be 4 times that
        assertEquals(expectedKg * 4, r.totalWeightKg(), 0.1);

        board.disconnect();
    }

    @Test
    void testLatestReadingUpdates() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration);

        // Emit first reading
        board.emit(400, 400, 400, 400);
        Thread.sleep(50);
        Optional<SensorReadingKg> first = collector.getLatestReading();
        assertTrue(first.isPresent());
        double firstTotal = first.get().totalWeightKg();

        // Emit different reading
        board.emit(600, 600, 600, 600);
        Thread.sleep(50);
        Optional<SensorReadingKg> second = collector.getLatestReading();
        assertTrue(second.isPresent());
        double secondTotal = second.get().totalWeightKg();

        // Second should be heavier than first
        assertTrue(secondTotal > firstTotal);

        board.disconnect();
    }

    @Test
    void testUnbalancedLoad() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration);

        // Emit unbalanced load: left side heavier than right
        board.emit(600, 200, 600, 200);

        Thread.sleep(50);

        Optional<SensorReadingKg> reading = collector.getLatestReading();

        assertTrue(reading.isPresent());
        SensorReadingKg r = reading.get();

        // Left side should be heavier
        double leftKg = 600 * (60.0 / 1023.0);
        double rightKg = 200 * (60.0 / 1023.0);

        assertEquals(leftKg, r.topLeftKg(), 0.1);
        assertEquals(rightKg, r.topRightKg(), 0.1);
        assertEquals(leftKg, r.bottomLeftKg(), 0.1);
        assertEquals(rightKg, r.bottomRightKg(), 0.1);

        // Total
        assertEquals(leftKg * 2 + rightKg * 2, r.totalWeightKg(), 0.1);

        board.disconnect();
    }

    @Test
    void testRealisticSimulation() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration);

        // Start realistic simulation
        board.startRealisticSimulation();

        // Collect for 500ms
        Thread.sleep(500);

        // Stop and get latest
        board.stopRealisticSimulation();
        Optional<SensorReadingKg> latest = collector.getLatestReading();

        // Should have received at least one reading
        assertTrue(latest.isPresent());

        SensorReadingKg r = latest.get();
        // Latest reading should have reasonable weight
        assertTrue(r.isReasonableWeight(),
                "Weight out of bounds: " + r.totalWeightKg() + " kg");
        // Realistic human weight: typically 50-150 kg
        assertTrue(r.totalWeightKg() > 25 && r.totalWeightKg() < 160,
                "Unrealistic weight: " + r.totalWeightKg() + " kg");

        // Verify reading count is high (should be ~50 readings at 100 Hz over 500ms)
        assertTrue(collector.getReadingCount() > 30);

        board.disconnect();
    }

    @Test
    void testZeroWeight() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration);

        // Emit zero reading (no weight)
        board.emit(0, 0, 0, 0);

        Thread.sleep(50);

        Optional<SensorReadingKg> reading = collector.getLatestReading();

        assertTrue(reading.isPresent());
        SensorReadingKg r = reading.get();

        assertEquals(0.0, r.topLeftKg(), 0.001);
        assertEquals(0.0, r.topRightKg(), 0.001);
        assertEquals(0.0, r.bottomLeftKg(), 0.001);
        assertEquals(0.0, r.bottomRightKg(), 0.001);
        assertEquals(0.0, r.totalWeightKg(), 0.001);

        board.disconnect();
    }

    @Test
    void testMaxWeight() throws Exception {
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        board.setup(null);
        board.connect(null);

        CalibratedReadingCollector collector = new CalibratedReadingCollector(board, calibration);

        // Emit max sensor value
        board.emit(1023, 1023, 1023, 1023);

        Thread.sleep(50);

        Optional<SensorReadingKg> reading = collector.getLatestReading();

        assertTrue(reading.isPresent());
        SensorReadingKg r = reading.get();

        // Each sensor should be ~60 kg
        assertEquals(60.0, r.topLeftKg(), 0.1);
        assertEquals(60.0, r.topRightKg(), 0.1);
        assertEquals(60.0, r.bottomLeftKg(), 0.1);
        assertEquals(60.0, r.bottomRightKg(), 0.1);

        // Total should be 240 kg (4 * 60)
        assertEquals(240.0, r.totalWeightKg(), 0.1);

        board.disconnect();
    }
}
