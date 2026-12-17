package com.forceboardmetrics.helper.app;

import com.forceboardmetrics.helper.boards.fake.FakeBoard;

/**
 * Main entry point for development and testing. Starts the app with a FakeBoard
 * running a realistic simulation.
 */
public class Main {

    public static void main(String[] args) throws Exception {
        FakeBoard board = new FakeBoard();
        AppManager app = new AppManager(board, 9090);

        // Setup shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutting down...");
            app.stopCollecting();
            app.stop();
            System.out.println("Done.");
        }));

        try {
            app.start();
            System.out.println("API server started on http://127.0.0.1:9090");
            System.out.println("  GET /status   - board and collection status");
            System.out.println("  GET /readings - buffered readings (drains buffer)");
            System.out.println();

            app.startCollecting();
            System.out.println("Collection started. Setting up FakeBoard simulation...");
            Thread.sleep(500);

            if (board instanceof FakeBoard fakeBoard) {
                fakeBoard.startRealisticSimulation();
                System.out.println("FakeBoard simulation running (centered → left → right → repeat)");
            }

            System.out.println("\nServer running. Press Ctrl+C to stop.\n");
            Thread.currentThread().join();
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
