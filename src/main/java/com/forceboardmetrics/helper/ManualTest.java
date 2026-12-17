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

        // Print the latest reading
        System.out.println("\nLatest reading (in kg):");
        var latestReading = app.getCollector().getLatestReading();
        if (latestReading.isPresent()) {
            var r = latestReading.get();
            System.out.printf("  TL: %.2f kg, TR: %.2f kg, BL: %.2f kg, BR: %.2f kg, Total: %.2f kg%n",
                    r.topLeftKg(), r.topRightKg(), r.bottomLeftKg(), r.bottomRightKg(), r.totalWeightKg());
        } else {
            System.out.println("  (no readings received)");
        }

        // Cleanup
        board.stopRealisticSimulation();
        app.stop();
        System.out.println("\nDone. Collected " + app.getCollector().getReadingCount() + " readings.");
    }
}
