package com.forceboardmetrics.helper.localapi;

import com.forceboardmetrics.helper.collection.TimestampedReading;
import java.util.List;

/**
 * Handler providing status and readings data to the local API server.
 */
public interface LocalApiHandler {

    /**
     * Returns the current status as JSON.
     * Example: {"connected": true, "readingCount": 1234, "bufferSize": 5}
     */
    String getStatusJson();

    /**
     * Returns buffered readings as JSON and clears the buffer.
     * Example: {"readings": [{"timestampMillis": 1234567890, "reading": {...}}]}
     */
    String getReadingsJson();
}
