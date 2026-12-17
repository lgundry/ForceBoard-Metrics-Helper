package com.forceboardmetrics.helper.boards.api;

/** Outcome of a board operation; failures always carry a message rather than being swallowed. */
public record OperationResult(boolean success, String message) {

    public static OperationResult ok() {
        return new OperationResult(true, "");
    }

    public static OperationResult failure(String message) {
        return new OperationResult(false, message);
    }
}
