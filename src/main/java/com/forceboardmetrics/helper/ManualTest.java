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

        // Create the app manager (HTTP API on 9090, WebSocket on 9091)
        SimplifiedAppManager app = new SimplifiedAppManager(board, calibration, 9090, 9091);

        // Start both API and WebSocket servers
        app.start();
        System.out.println("API server started on http://127.0.0.1:9090");
        System.out.println("WebSocket server started on ws://127.0.0.1:9091/readings");

        // Connect and start collecting
        app.startCollecting();
        System.out.println("Board connected and ready to collect");

        // Start realistic simulation
        board.startRealisticSimulation();
        System.out.println("Simulation started");

        // Run for 5 seconds
        System.out.println("\nCollecting for 5 seconds...");
        System.out.println("\nOpen a browser and try:");
        System.out.println("  HTTP polling: curl http://127.0.0.1:9090/readings");
        System.out.println("  WebSocket client: wscat -c ws://127.0.0.1:9091/readings");
        System.out.println("  Status: curl http://127.0.0.1:9090/status\n");
        
        Thread.sleep(5000);

        // Print some stats
        System.out.println("\nCollection stats:");
        System.out.println("  Total readings collected: " + app.getCollector().getReadingCount());
        System.out.println("  WebSocket clients connected: " + app.getWebSocketServer().getConnectionCount());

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
