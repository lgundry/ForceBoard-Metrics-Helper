package com.forceboardmetrics.helper.boards.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Reusable contract every {@link Board} implementation must pass. */
public abstract class BoardContractTest {

    protected abstract Board createBoard();

    @Test
    void startsDisconnected() {
        assertEquals(ConnectionState.DISCONNECTED, createBoard().state());
    }

    @Test
    void connectsAfterSetup() {
        Board board = createBoard();
        assertTrue(board.setup(null).success());
        assertTrue(board.connect(null).success());
        assertEquals(ConnectionState.CONNECTED, board.state());
    }

    @Test
    void failedOperationsReportAMessage() {
        Board board = createBoard();
        OperationResult result = board.calibrateZero();
        assertFalse(result.success());
        assertFalse(result.message().isBlank());
    }

    @Test
    void disconnectIsIdempotent() {
        Board board = createBoard();
        board.setup(null);
        board.connect(null);
        board.disconnect();
        board.disconnect();
        assertEquals(ConnectionState.DISCONNECTED, board.state());
    }

    @Test
    void lightRequiresConnection() {
        assertFalse(createBoard().setLight(true));
    }
}
