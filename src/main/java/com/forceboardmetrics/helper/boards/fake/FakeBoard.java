package com.forceboardmetrics.helper.boards.fake;

import com.forceboardmetrics.helper.boards.api.Board;
import com.forceboardmetrics.helper.boards.api.BoardCapability;
import com.forceboardmetrics.helper.boards.api.BoardReading;
import com.forceboardmetrics.helper.boards.api.ConnectionState;
import com.forceboardmetrics.helper.boards.api.OperationResult;
import java.util.Set;
import java.util.function.Consumer;

/** Deterministic in-memory board for tests; readings are pushed manually via {@link #emit}. */
public final class FakeBoard implements Board {

    private volatile ConnectionState state = ConnectionState.DISCONNECTED;
    private volatile Consumer<BoardReading> listener;
    private volatile boolean light;
    private boolean ready;
    private long sequence;

    @Override
    public synchronized OperationResult setup(String address) {
        ready = true;
        return OperationResult.ok();
    }

    @Override
    public synchronized OperationResult connect(String address) {
        if (!ready) {
            state = ConnectionState.ERROR;
            return OperationResult.failure("Board has not been set up");
        }
        state = ConnectionState.CONNECTED;
        return OperationResult.ok();
    }

    @Override
    public OperationResult calibrateZero() {
        if (state != ConnectionState.CONNECTED) {
            return OperationResult.failure("Board is not connected");
        }
        return OperationResult.ok();
    }

    @Override
    public synchronized void disconnect() {
        state = ConnectionState.DISCONNECTED;
        light = false;
    }

    @Override
    public ConnectionState state() {
        return state;
    }

    @Override
    public Set<BoardCapability> capabilities() {
        return Set.of(BoardCapability.INDICATOR_LIGHT);
    }

    @Override
    public boolean setLight(boolean on) {
        if (state != ConnectionState.CONNECTED) {
            return false;
        }
        light = on;
        return true;
    }

    public boolean isLightOn() {
        return light;
    }

    @Override
    public void setReadingListener(Consumer<BoardReading> listener) {
        this.listener = listener;
    }

    /** Delivers a reading to the listener if connected; returns whether it was delivered. */
    public synchronized boolean emit(int topLeft, int topRight, int bottomLeft, int bottomRight) {
        Consumer<BoardReading> target = listener;
        if (state != ConnectionState.CONNECTED || target == null) {
            return false;
        }
        target.accept(new BoardReading(sequence++, topLeft, topRight, bottomLeft, bottomRight));
        return true;
    }
}
