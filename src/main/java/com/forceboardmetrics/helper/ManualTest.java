package com.forceboardmetrics.helper;

import com.forceboardmetrics.helper.app.SimplifiedAppManager;
import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.boards.fake.FakeBoard;

/**
 * Quick manual test to verify the data pipeline is working.
 */
public class ManualTest {

    public static void main(String[] args) throws Exception {
        // Create a fake board with Wii Balance Board calibration
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        // Create the app manager
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration, 9090);

        // Start the HTTP API server
        app.start();
        System.out.println("API server started on http://127.0.0.1:9090");

        // Connect and start collecting
        app.startCollecting();
        System.out.println("Board connected and ready to collect");

        // Start realistic simulation
        board.startRealisticSimulation();
        System.out.println("Simulation started");

        // Run for 5 seconds
        System.out.println("\nCollecting for 5 seconds...");
        Thread.sleep(5000);

        // Print some stats
        System.out.println("\nCollection stats:");
        System.out.println("  Total readings collected: " + app.getCollector().getReadingCount());
        System.out.println("  Readings in buffer: " + app.getCollector().getBufferedCount());

        // Print some actual readings
        System.out.println("\nSample readings (in kg):");
        var readings = app.getCollector().drain();
        for (int i = 0; i < Math.min(5, readings.size()); i++) {
            var r = readings.get(i);
            System.out.printf("  TL: %.2f kg, TR: %.2f kg, BL: %.2f kg, BR: %.2f kg, Total: %.2f kg%n",
                    r.topLeftKg(), r.topRightKg(), r.bottomLeftKg(), r.bottomRightKg(), r.totalWeightKg());
        }

        // Cleanup
        board.stopRealisticSimulation();
        app.stop();
        System.out.println("\nDone. Collected " + app.getCollector().getReadingCount() + " readings.");
    }
}
