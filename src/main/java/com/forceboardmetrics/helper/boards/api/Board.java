package com.forceboardmetrics.helper.boards.api;

import java.util.Set;
import java.util.function.Consumer;

/**
 * Contract every supported board model implements. Implementations must not block the
 * receiving thread: readings are delivered to the listener without long-running work.
 */
public interface Board extends AutoCloseable {

    /** Discovers, pairs, or otherwise prepares the device. */
    OperationResult setup(String address);

    /** Establishes the connection. */
    OperationResult connect(String address);

    /** Calibrates the zero baseline. */
    OperationResult calibrateZero();

    /** Disconnects and releases resources. Safe to call repeatedly. */
    void disconnect();

    ConnectionState state();

    Set<BoardCapability> capabilities();

    /** Controls the indicator light; returns false if unsupported or not connected. */
    boolean setLight(boolean on);

    /** Registers the listener receiving raw readings; pass null to remove it. */
    void setReadingListener(Consumer<BoardReading> listener);

    @Override
    default void close() {
        disconnect();
    }
}
