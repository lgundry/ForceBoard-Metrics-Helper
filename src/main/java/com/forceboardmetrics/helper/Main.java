package com.forceboardmetrics.helper;

import com.forceboardmetrics.helper.app.SimplifiedAppManager;
import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.boards.fake.FakeBoard;

/**
 * MVP entry point: Stream simulated weight data in kilograms via HTTP and WebSocket.
 * Connect to localhost to get:
 *   - HTTP API on :9090
 *     - GET /status: board connection status and collection stats
 *     - GET /readings: sensor values in kg
 *   - WebSocket on :9091/readings: real-time sensor streams
 */
public class Main {

    public static void main(String[] args) throws Exception {
        // Create a fake board with Wii Balance Board calibration
        FakeBoard board = new FakeBoard();
        BoardCalibration calibration = BoardCalibration.wiiBalanceBoard();

        // Create the app manager with both HTTP (9090) and WebSocket (9091)
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration, 9090, 9091);

        // Setup shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutting down...");
            app.stop();
            System.out.println("Done.");
        }));

        try {
            // Start both servers
            app.start();
            System.out.println("HTTP API server started on http://127.0.0.1:9090");
            System.out.println("HTTP Endpoints:");
            System.out.println("  GET  /status   - board status and collection stats");
            System.out.println("  GET  /readings - sensor values in kg");
            System.out.println("  GET  /boards   - available boards");
            System.out.println();
            System.out.println("WebSocket server started on ws://127.0.0.1:9091");
            System.out.println("WebSocket Endpoints:");
            System.out.println("  ws://127.0.0.1:9091/readings - live sensor stream (JSON per reading)");
            System.out.println();

            // Start collecting and simulating
            app.startCollecting();
            System.out.println("Connected to board and starting collection...");
            
            board.startRealisticSimulation();
            System.out.println("Simulating realistic weight shifts (centered → left → right → repeat)");

            System.out.println("\nData flow: FakeBoard → Calibration → HTTP + WebSocket");
            System.out.println("Server running. Press Ctrl+C to stop.\n");
            Thread.currentThread().join();
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
