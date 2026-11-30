package com.iacademy.cstimer.stats;

import java.util.Objects;
import com.iacademy.cstimer.entity.Penalty;

/**
 * One solve as the statistics see it: the raw time and the penalty. Plain Java, no database or Spring types, so
 * {@link StatsCalculator} can be tested with ordinary lists.
 */
public record SolveTime(long timeMs, Penalty penalty) {
    public SolveTime {
        Objects.requireNonNull(penalty, "penalty");
        if (timeMs < 0) {
            throw new IllegalArgumentException("timeMs must not be negative: " + timeMs);
        }
    }

    public static SolveTime of(long timeMs) {
        return new SolveTime(timeMs, Penalty.NONE);
    }

    public boolean isDnf() {
        return penalty == Penalty.DNF;
    }

    /** The time used by statistics: the raw time, plus 2000 ms for PLUS_TWO. Not defined for a DNF. */
    public long effectiveTimeMs() {
        return switch (penalty) {
            case NONE -> timeMs;
            case PLUS_TWO -> timeMs + 2000;
            case DNF -> throw new IllegalStateException("A DNF has no time");
        };
    }
}
