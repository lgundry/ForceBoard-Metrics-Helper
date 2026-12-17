package com.forceboardmetrics.helper.processing;

import com.forceboardmetrics.helper.collection.ReadingCollector;
import com.forceboardmetrics.helper.collection.TimestampedReading;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Processes raw timestamped readings through validation pipeline and delivers
 * processed readings to listeners. Runs in the collector's thread context.
 */
public final class DataProcessor {

    private final ReadingCollector collector;
    private volatile Consumer<ProcessedReading> listener;
    private final AtomicLong processedCount = new AtomicLong(0);
    private final AtomicLong invalidCount = new AtomicLong(0);

    public DataProcessor(ReadingCollector collector) {
        this.collector = collector;
        // We'll process when drained from the collector
    }

    /**
     * Processes all raw readings in the collector's buffer through the validation pipeline.
     * Returns processed readings and clears the collector's buffer.
     */
    public List<ProcessedReading> drain() {
        List<TimestampedReading> raw = collector.drain();
        List<ProcessedReading> processed = new ArrayList<>(raw.size());

        for (TimestampedReading tr : raw) {
            ProcessedReading pr = ValidationProcessor.validate(tr);
            processed.add(pr);
            processedCount.incrementAndGet();

            if (!pr.valid()) {
                invalidCount.incrementAndGet();
            }

            Consumer<ProcessedReading> target = listener;
            if (target != null) {
                target.accept(pr);
            }
        }

        return processed;
    }

    /**
     * Sets a listener that will be called for each processed reading.
     */
    public void setListener(Consumer<ProcessedReading> listener) {
        this.listener = listener;
    }

    /**
     * Returns the total number of readings processed.
     */
    public long getProcessedCount() {
        return processedCount.get();
    }

    /**
     * Returns the total number of invalid readings detected.
     */
    public long getInvalidCount() {
        return invalidCount.get();
    }

    /**
     * Returns the number of valid readings (processed - invalid).
     */
    public long getValidCount() {
        return getProcessedCount() - getInvalidCount();
    }
}
