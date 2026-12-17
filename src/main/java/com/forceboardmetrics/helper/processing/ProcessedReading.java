package com.forceboardmetrics.helper.processing;

import com.forceboardmetrics.helper.collection.TimestampedReading;

/**
 * A processed reading with validation status. Raw sensor values are validated and flagged
 * if anomalies are detected. Provides a stable interface for the web app.
 */
public record ProcessedReading(
        long timestampMillis,
        int topLeft,
        int topRight,
        int bottomLeft,
        int bottomRight,
        boolean valid,
        String validationMessage) {

    public static ProcessedReading fromRaw(TimestampedReading raw) {
        return ValidationProcessor.validate(raw);
    }

    /**
     * Returns true if this reading passed validation.
     */
    public boolean isValid() {
        return valid;
    }

    /**
     * Returns a human-readable validation error message if the reading is invalid.
     */
    public String getValidationMessage() {
        return validationMessage;
    }
}
