package com.forceboardmetrics.helper.app;

import com.forceboardmetrics.helper.boards.api.Board;
import com.forceboardmetrics.helper.collection.ReadingCollector;
import com.forceboardmetrics.helper.collection.TimestampedReading;
import com.forceboardmetrics.helper.localapi.LocalApiHandler;
import com.forceboardmetrics.helper.localapi.LocalApiServer;
import java.io.IOException;
import java.util.List;

/**
 * Application manager that coordinates the board, collector, and local API server.
 * Provides a simple unified interface for setup, running, and shutdown.
 */
public final class AppManager implements LocalApiHandler {

    private final Board board;
    private final ReadingCollector collector;
    private final LocalApiServer apiServer;
    private volatile boolean collecting;

    public AppManager(Board board, int apiPort) {
        this.board = board;
        this.collector = new ReadingCollector(board, 1000);
        this.apiServer = new LocalApiServer(apiPort);
        this.apiServer.setHandler(this);
        this.collecting = false;
    }

    public AppManager(Board board) {
        this(board, 9090);
    }

    /**
     * Initializes and starts the API server.
     */
    public void start() throws IOException {
        apiServer.start();
    }

    /**
     * Stops the API server and collector.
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
     * Returns the reading collector.
     */
    public ReadingCollector getCollector() {
        return collector;
    }

    @Override
    public String getStatusJson() {
        return String.format(
                "{\"connected\":%b,\"collecting\":%b,\"readingCount\":%d,\"bufferSize\":%d}",
                board.state().name().equals("CONNECTED"),
                collecting,
                collector.getReadingCount(),
                collector.getBufferedCount());
    }

    @Override
    public String getReadingsJson() {
        List<TimestampedReading> readings = collector.drain();
        StringBuilder sb = new StringBuilder();
        sb.append("{\"readings\":[");

        for (int i = 0; i < readings.size(); i++) {
            if (i > 0) sb.append(",");
            TimestampedReading tr = readings.get(i);
            sb.append(String.format(
                    "{\"timestampMillis\":%d,\"sequence\":%d,\"topLeft\":%d,\"topRight\":%d,\"bottomLeft\":%d,\"bottomRight\":%d}",
                    tr.timestampMillis(),
                    tr.reading().sequence(),
                    tr.reading().topLeft(),
                    tr.reading().topRight(),
                    tr.reading().bottomLeft(),
                    tr.reading().bottomRight()));
        }

        sb.append("]}");
        return sb.toString();
    }
}
