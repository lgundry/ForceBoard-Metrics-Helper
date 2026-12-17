package com.forceboardmetrics.helper.boards.fake;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.forceboardmetrics.helper.boards.api.Board;
import com.forceboardmetrics.helper.boards.api.BoardContractTest;
import com.forceboardmetrics.helper.boards.api.BoardReading;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FakeBoardTest extends BoardContractTest {

    @Override
    protected Board createBoard() {
        return new FakeBoard();
    }

    @Test
    void deliversSequencedReadingsOnlyWhenConnected() {
        FakeBoard board = new FakeBoard();
        List<BoardReading> received = new ArrayList<>();
        board.setReadingListener(received::add);

        assertFalse(board.emit(1, 2, 3, 4));

        board.setup(null);
        board.connect(null);
        assertTrue(board.emit(1, 2, 3, 4));
        assertTrue(board.emit(5, 6, 7, 8));

        assertEquals(2, received.size());
        assertEquals(0, received.get(0).sequence());
        assertEquals(1, received.get(1).sequence());
    }
}
