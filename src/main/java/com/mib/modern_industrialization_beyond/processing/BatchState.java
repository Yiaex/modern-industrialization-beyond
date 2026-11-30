package com.mib.modern_industrialization_beyond.processing;

/**
 * Deterministic finite state machine states for a Beyond processing batch.
 */
public enum BatchState {
    IDLE,
    RUNNING,
    PAUSED_NO_POWER,
    PAUSED_STRUCTURE,
    DELIVERING;

    public static BatchState byOrdinal(int ordinal) {
        BatchState[] values = values();
        return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : IDLE;
    }
}
