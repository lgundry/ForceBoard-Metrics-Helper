package com.forceboardmetrics.helper.app;

import com.forceboardmetrics.helper.boards.api.Board;
import com.forceboardmetrics.helper.boards.api.SensorReadingKg;
import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.collection.CalibratedReadingCollector;
import com.forceboardmetrics.helper.localapi.LocalApiHandler;
import com.forceboardmetrics.helper.localapi.LocalApiServer;
import com.forceboardmetrics.helper.localapi.WebSocketServer;
import java.io.IOException;

/**
 * Simplified application manager for the MVP.
 * Data flow: Board → Calibration → HTTP API + WebSocket Server → Web App
 * No validation/processing overhead; just stream latest kg reading.
 * 
 * API returns only the latest reading (not buffered history).
 * This prevents backlog and lets the web app control polling rate for 60+ Hz updates.
 * 
 * WebSocket provides real-time streaming for connected clients.
 */
public final class SimplifiedAppManager implements LocalApiHandler {

    private final Board board;
    private final BoardCalibration calibration;
    private final CalibratedReadingCollector collector;
    private final LocalApiServer apiServer;
    private final WebSocketServer wsServer;
    private volatile boolean collecting;
    private volatile SensorReadingKg lastBroadcastReading;

    public SimplifiedAppManager(Board board, BoardCalibration calibration, int apiPort, int wsPort) {
        this.board = board;
        this.calibration = calibration;
        this.collector = new CalibratedReadingCollector(board, calibration);
        this.apiServer = new LocalApiServer(apiPort);
        this.wsServer = new WebSocketServer(wsPort);
        this.apiServer.setHandler(this);
        this.collecting = false;
        this.lastBroadcastReading = null;
        
        // Bridge: forward latest readings to WebSocket clients
        // Use a background thread to broadcast readings that have changed
        startBroadcastThread();
    }

    public SimplifiedAppManager(Board board, BoardCalibration calibration, int apiPort) {
        this(board, calibration, apiPort, 9091);
    }

    public SimplifiedAppManager(Board board, BoardCalibration calibration) {
        this(board, calibration, 9090, 9091);
    }

    /**
     * Initializes and starts both API and WebSocket servers.
     */
    public void start() throws IOException {
        apiServer.start();
        wsServer.start();
    }

    /**
     * Stops both servers and collection.
     */
    public void stop() {
        stopCollecting();
        apiServer.stop();
        wsServer.stop();
    }

    /**
     * Connects to the board and starts collecting readings.
     */
    public void startCollecting() {
        if (collecting) {
            return;
        }

        if (board.setup(null).success() && board.connect(null).success()) {
            if (board.calibrateZero().success()) {
                collecting = true;
            }
        }
    }

    /**
     * Stops collecting readings and disconnects from the board.
     */
    public void stopCollecting() {
        if (!collecting) {
            return;
        }
        collecting = false;
        collector.stop();
        board.disconnect();
    }

    /**
     * Returns true if actively collecting readings.
     */
    public boolean isCollecting() {
        return collecting;
    }

    /**
     * Returns the board instance.
     */
    public Board getBoard() {
        return board;
    }

    /**
     * Returns the collector instance.
     */
    public CalibratedReadingCollector getCollector() {
        return collector;
    }

    /**
     * Returns the WebSocket server instance.
     */
    public WebSocketServer getWebSocketServer() {
        return wsServer;
    }

    @Override
    public String getStatusJson() {
        return String.format(
                "{\"connected\":%b,\"collecting\":%b,\"readingCount\":%d,\"board\":\"%s\",\"wsConnections\":%d}",
                board.state().name().equals("CONNECTED"),
                collecting,
                collector.getReadingCount(),
                calibration.getBoardName(),
                wsServer.getConnectionCount());
    }

    @Override
    public String getReadingsJson() {
        // Return only the latest reading (not buffered history)
        var reading = collector.getLatestReading();
        
        if (reading.isEmpty()) {
            return "{\"reading\":null}";
        }
        
        SensorReadingKg r = reading.get();
        return String.format(
                "{\"reading\":{\"timestampMillis\":%d,\"topLeftKg\":%.2f,\"topRightKg\":%.2f,\"bottomLeftKg\":%.2f,\"bottomRightKg\":%.2f,\"totalWeightKg\":%.2f}}",
                r.timestampMillis(),
                r.topLeftKg(),
                r.topRightKg(),
                r.bottomLeftKg(),
                r.bottomRightKg(),
                r.totalWeightKg());
    }

    /**
     * Start a background thread that broadcasts readings to WebSocket clients.
     * Only broadcasts if the reading has changed from the last broadcast.
     */
    private void startBroadcastThread() {
        Thread broadcastThread = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(10); // Broadcast ~100 Hz, matching reading frequency
                    
                    if (!collecting) {
                        continue;
                    }

                    var reading = collector.getLatestReading();
                    if (reading.isPresent()) {
                        SensorReadingKg current = reading.get();
                        
                        // Only broadcast if reading is different (timestamp change)
                        if (lastBroadcastReading == null || 
                            current.timestampMillis() != lastBroadcastReading.timestampMillis()) {
                            wsServer.broadcast(current);
                            lastBroadcastReading = current;
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, "WebSocket-Broadcast-Thread");
        
        broadcastThread.setDaemon(true);
        broadcastThread.start();
    }
}
