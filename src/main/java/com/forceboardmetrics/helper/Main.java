package com.forceboardmetrics.helper;

import com.forceboardmetrics.helper.app.SimplifiedAppManager;
import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.boards.fake.FakeBoard;

/**
 * MVP entry point: Stream simulated weight data in kilograms.
 * Connect to localhost:9090 to get:
 *   - GET /status: board connection status and collection stats
 *   - GET /readings: sensor values in kg
 */
public class Main {

    public static void main(String[] args) throws Exception {
        // Create a fake board with Wii Balance Board calibration
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        // Create the app manager (simplified pipeline: Board → Calibration → API)
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration, 9090);

        // Setup shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutting down...");
            app.stop();
            System.out.println("Done.");
        }));

        try {
            // Start the HTTP API server
            app.start();
            System.out.println("API server started on http://127.0.0.1:9090");
            System.out.println("Endpoints:");
            System.out.println("  GET  /status   - board status and collection stats");
            System.out.println("  GET  /readings - sensor values in kg (drains buffer)");
            System.out.println("  GET  /boards   - available boards");
            System.out.println();

            // Start collecting and simulating
            app.startCollecting();
            System.out.println("Connected to board and starting collection...");
            
            board.startRealisticSimulation();
            System.out.println("Simulating realistic weight shifts (centered → left → right → repeat)");

            System.out.println("\nData flow: FakeBoard → Calibration → HTTP API");
            System.out.println("Server running. Press Ctrl+C to stop.\n");
            Thread.currentThread().join();
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
