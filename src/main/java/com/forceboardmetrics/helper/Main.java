package com.forceboardmetrics.helper;

import com.forceboardmetrics.helper.app.SimplifiedAppManager;
import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.boards.fake.FakeBoard;

/**
 * MVP entry point: Stream simulated weight data in kilograms.
 * Connect to localhost:9090 to get:
 *   - GET /status: board connection status
 *   - GET /readings: sensor values in kg
 */
public class Main {

    public static void main(String[] args) throws Exception {
        // Create a fake board with Wii Balance Board calibration
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        // Create the app manager (simplified pipeline: Board → Calibration → API)
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration, 9090);

        // Start the HTTP API server
        app.start();
        System.out.println("API server started on http://127.0.0.1:9090");

        // Start collecting and simulating
        app.startCollecting();
        System.out.println("Board connected and simulating. Endpoints:");
        System.out.println("  GET http://127.0.0.1:9090/status   - board status");
        System.out.println("  GET http://127.0.0.1:9090/readings  - sensor values in kg");

        // Run for 30 seconds as a demo
        Thread.sleep(30000);

        // Cleanup
        app.stop();
        System.out.println("Done. Collected " + app.getCollector().getReadingCount() + " readings.");
    }
}
