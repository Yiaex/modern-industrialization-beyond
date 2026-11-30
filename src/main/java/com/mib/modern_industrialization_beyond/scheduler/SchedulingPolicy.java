package com.mib.modern_industrialization_beyond.scheduler;

/**
 * Scheduling policy for selecting recipes and queues on Beyond multiblock machines.
 */
public enum SchedulingPolicy {
    ROUND_ROBIN,
    HIGHEST_EFFICIENCY,
    SHORTEST_JOB_FIRST,
    FIFO;

    public static SchedulingPolicy byOrdinal(int ordinal) {
        SchedulingPolicy[] values = values();
        return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : ROUND_ROBIN;
    }
}
