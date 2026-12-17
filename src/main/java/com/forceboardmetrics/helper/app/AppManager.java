package com.forceboardmetrics.helper.app;

import com.forceboardmetrics.helper.boards.api.Board;
import com.forceboardmetrics.helper.collection.ReadingCollector;
import com.forceboardmetrics.helper.processing.DataProcessor;
import com.forceboardmetrics.helper.processing.ProcessedReading;
import com.forceboardmetrics.helper.localapi.LocalApiHandler;
import com.forceboardmetrics.helper.localapi.LocalApiServer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Application manager that coordinates the board, collector, processor, and local API server.
 * Provides a simple unified interface for setup, running, and shutdown.
 * 
 * Data flow: Board → Collector → Processor (validation) → API Server → Web App
 */
public final class AppManager implements LocalApiHandler {

    private final Board board;
    private final ReadingCollector collector;
    private final DataProcessor processor;
    private final LocalApiServer apiServer;
    private final List<ProcessedReading> lastProcessedBatch = new ArrayList<>();
    private volatile boolean collecting;

    public AppManager(Board board, int apiPort) {
        this.board = board;
        this.collector = new ReadingCollector(board, 1000);
        this.processor = new DataProcessor(collector);
        this.apiServer = new LocalApiServer(apiPort);
        this.apiServer.setHandler(this);
        this.collecting = false;

        // Processor broadcasts readings to any connected clients
        processor.setListener(pr -> {
            synchronized (lastProcessedBatch) {
                lastProcessedBatch.add(pr);
            }
        });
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
     * Stops the API server and processor.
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

    /**
     * Returns the data processor.
     */
    public DataProcessor getProcessor() {
        return processor;
    }

    @Override
    public String getStatusJson() {
        return String.format(
                "{\"connected\":%b,\"collecting\":%b,\"readingCount\":%d,\"processedCount\":%d,\"validCount\":%d,\"invalidCount\":%d,\"bufferSize\":%d}",
                board.state().name().equals("CONNECTED"),
                collecting,
                collector.getReadingCount(),
                processor.getProcessedCount(),
                processor.getValidCount(),
                processor.getInvalidCount(),
                collector.getBufferedCount());
    }

    @Override
    public String getReadingsJson() {
        // Process raw readings through the validation pipeline
        List<ProcessedReading> readings = processor.drain();

        StringBuilder sb = new StringBuilder();
        sb.append("{\"readings\":[");

        for (int i = 0; i < readings.size(); i++) {
            if (i > 0) sb.append(",");
            ProcessedReading pr = readings.get(i);
            sb.append(String.format(
                    "{\"timestampMillis\":%d,\"topLeft\":%d,\"topRight\":%d,\"bottomLeft\":%d,\"bottomRight\":%d,\"valid\":%b,\"validationMessage\":\"%s\"}",
                    pr.timestampMillis(),
                    pr.topLeft(),
                    pr.topRight(),
                    pr.bottomLeft(),
                    pr.bottomRight(),
                    pr.valid(),
                    pr.getValidationMessage().replace("\"", "\\\"")));
        }

        sb.append("]}");
        return sb.toString();
    }
}
