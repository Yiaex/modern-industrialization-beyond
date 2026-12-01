package com.mib.modern_industrialization_beyond.processing;

/**
 * Diagnostic reason explaining why a machine or logical thread is paused or waiting.
 */
public enum PauseReason {
    NONE,
    DISABLED_BY_USER,
    REDSTONE_DISABLED,
    STRUCTURE_INVALID,
    NO_RECIPE_MATCH,
    MISSING_INPUT,
    TIER_TOO_LOW,
    CONDITION_FAILED,
    INSUFFICIENT_POWER,
    OUTPUT_BLOCKED,
    RECIPE_UNAVAILABLE;

    public static PauseReason byOrdinal(int ordinal) {
        PauseReason[] values = values();
        return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : NONE;
    }
}
