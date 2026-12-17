package com.forceboardmetrics.helper.boards.fake;

import com.forceboardmetrics.helper.boards.api.Board;
import com.forceboardmetrics.helper.boards.api.BoardCapability;
import com.forceboardmetrics.helper.boards.api.BoardReading;
import com.forceboardmetrics.helper.boards.api.ConnectionState;
import com.forceboardmetrics.helper.boards.api.OperationResult;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Deterministic in-memory board for tests and development.
 * Supports manual test-data injection via {@link #emit} and automatic realistic-pattern
 * generation via {@link #startRealisticSimulation}.
 */
public final class FakeBoard implements Board {

    private volatile ConnectionState state = ConnectionState.DISCONNECTED;
    private volatile Consumer<BoardReading> listener;
    private volatile boolean light;
    private boolean ready;
    private long sequence;

    private volatile boolean simulationRunning;
    private Thread simulationThread;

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
        stopRealisticSimulation();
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

    /**
     * Starts an automatic simulation generating realistic weight-shift patterns at ~10 ms intervals.
     * The simulation alternates between standing centered, shifting left, and shifting right.
     * Call {@link #stopRealisticSimulation} to stop.
     */
    public synchronized void startRealisticSimulation() {
        if (simulationRunning) {
            return;
        }
        if (state != ConnectionState.CONNECTED) {
            throw new IllegalStateException("Board must be connected before starting simulation");
        }

        simulationRunning = true;
        simulationThread = new Thread(this::runSimulation, "FakeBoardSimulation");
        simulationThread.setDaemon(true);
        simulationThread.start();
    }

    /** Stops the realistic simulation if running. */
    public synchronized void stopRealisticSimulation() {
        if (!simulationRunning) {
            return;
        }
        simulationRunning = false;
        if (simulationThread != null) {
            try {
                simulationThread.join(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            simulationThread = null;
        }
    }

    private void runSimulation() {
        java.util.Random random = new java.util.Random();
        int phase = 0;
        long phaseStartTime = System.currentTimeMillis();

        while (simulationRunning) {
            long now = System.currentTimeMillis();
            long elapsedInPhase = now - phaseStartTime;

            int tl, tr, bl, br;

            if (phase == 0) {
                // Centered stance (phase lasts 3 seconds)
                if (elapsedInPhase > 3000) {
                    phase = 1;
                    phaseStartTime = now;
                    continue;
                }
                // Realistic variation around center
                int baseForce = 450;
                tl = baseForce + random.nextInt(50) - 25;
                tr = baseForce + random.nextInt(50) - 25;
                bl = baseForce + random.nextInt(50) - 25;
                br = baseForce + random.nextInt(50) - 25;
            } else if (phase == 1) {
                // Shift left (phase lasts 2 seconds)
                if (elapsedInPhase > 2000) {
                    phase = 2;
                    phaseStartTime = now;
                    continue;
                }
                // Increase left side, decrease right side
                float progress = elapsedInPhase / 2000f;
                int leftForce = (int) (450 + 150 * progress);
                int rightForce = (int) (450 - 100 * progress);
                tl = leftForce + random.nextInt(30) - 15;
                tr = leftForce + random.nextInt(30) - 15;
                bl = rightForce + random.nextInt(30) - 15;
                br = rightForce + random.nextInt(30) - 15;
            } else {
                // Shift right (phase lasts 2 seconds)
                if (elapsedInPhase > 2000) {
                    phase = 0;
                    phaseStartTime = now;
                    continue;
                }
                // Increase right side, decrease left side
                float progress = elapsedInPhase / 2000f;
                int rightForce = (int) (450 + 150 * progress);
                int leftForce = (int) (450 - 100 * progress);
                tl = leftForce + random.nextInt(30) - 15;
                tr = leftForce + random.nextInt(30) - 15;
                bl = rightForce + random.nextInt(30) - 15;
                br = rightForce + random.nextInt(30) - 15;
            }

            // Clamp all values to valid range [0, 1023]
            tl = Math.max(0, Math.min(1023, tl));
            tr = Math.max(0, Math.min(1023, tr));
            bl = Math.max(0, Math.min(1023, bl));
            br = Math.max(0, Math.min(1023, br));

            emit(tl, tr, bl, br);

            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
