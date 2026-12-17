package com.forceboardmetrics.helper.app;

import com.forceboardmetrics.helper.boards.api.Board;
import com.forceboardmetrics.helper.boards.api.SensorReadingKg;
import com.forceboardmetrics.helper.boards.calibration.BoardCalibration;
import com.forceboardmetrics.helper.collection.CalibratedReadingCollector;
import com.forceboardmetrics.helper.localapi.LocalApiHandler;
import com.forceboardmetrics.helper.localapi.LocalApiServer;
import java.io.IOException;
import java.util.List;

/**
 * Simplified application manager for the MVP.
 * Data flow: Board → Calibration → API Server → Web App
 * No validation/processing overhead; just stream kg values.
 */
public final class SimplifiedAppManager implements LocalApiHandler {

    private final Board board;
    private final BoardCalibration calibration;
    private final CalibratedReadingCollector collector;
    private final LocalApiServer apiServer;
    private volatile boolean collecting;

    public SimplifiedAppManager(Board board, BoardCalibration calibration, int apiPort) {
        this.board = board;
        this.calibration = calibration;
        this.collector = new CalibratedReadingCollector(board, calibration, 1000);
        this.apiServer = new LocalApiServer(apiPort);
        this.apiServer.setHandler(this);
        this.collecting = false;
    }

    public SimplifiedAppManager(Board board, BoardCalibration calibration) {
        this(board, calibration, 9090);
    }

    /**
     * Initializes and starts the API server.
     */
    public void start() throws IOException {
        apiServer.start();
    }

    /**
     * Stops the API server and collection.
     */
    public void stop() {
        stopCollecting();
        apiServer.stop();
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

    @Override
    public String getStatusJson() {
        return String.format(
                "{\"connected\":%b,\"collecting\":%b,\"readingCount\":%d,\"bufferSize\":%d,\"board\":\"%s\"}",
                board.state().name().equals("CONNECTED"),
                collecting,
                collector.getReadingCount(),
                collector.getBufferedCount(),
                calibration.getBoardName());
    }

    @Override
    public String getReadingsJson() {
        List<SensorReadingKg> readings = collector.drain();

        StringBuilder sb = new StringBuilder();
        sb.append("{\"readings\":[");

        for (int i = 0; i < readings.size(); i++) {
            if (i > 0) sb.append(",");
            SensorReadingKg reading = readings.get(i);
            sb.append(String.format(
                    "{\"timestampMillis\":%d,\"topLeftKg\":%.2f,\"topRightKg\":%.2f,\"bottomLeftKg\":%.2f,\"bottomRightKg\":%.2f,\"totalWeightKg\":%.2f}",
                    reading.timestampMillis(),
                    reading.topLeftKg(),
                    reading.topRightKg(),
                    reading.bottomLeftKg(),
                    reading.bottomRightKg(),
                    reading.totalWeightKg()));
        }

        sb.append("]}");
        return sb.toString();
    }
}
