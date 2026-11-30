package com.iacademy.cstimer.stats;

/**
 * The result of one statistic that exists: either a time in milliseconds or a DNF. A statistic that cannot be
 * computed yet (for example ao100 with 99 solves) is not a StatValue at all: it is {@code null}.
 *
 * @param timeMs the time in milliseconds, or {@code null} when the result is a DNF
 * @param dnf    true when the result is a DNF
 */
public record StatValue(Long timeMs, boolean dnf) {
    public static final StatValue DNF = new StatValue(null, true);

    public StatValue {
        if (dnf == (timeMs != null)) {
            throw new IllegalArgumentException("A StatValue is either a time or a DNF");
        }
        if (timeMs != null && timeMs < 0) {
            throw new IllegalArgumentException("timeMs must not be negative: " + timeMs);
        }
    }

    public static StatValue time(long timeMs) {
        return new StatValue(timeMs, false);
    }
}
