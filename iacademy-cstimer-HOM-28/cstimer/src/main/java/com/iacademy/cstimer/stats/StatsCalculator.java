package com.iacademy.cstimer.stats;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Session statistics for a 3x3 timer. Plain Java: no Spring, no database.
 *
 * <p>Input: the solves of one session in the order they were solved, oldest first.
 *
 * <p>Rules:
 * <ul>
 *   <li><b>Effective time</b>: the raw time, plus 2000 ms for a +2. A DNF has no time.</li>
 *   <li><b>Rounding</b>: every mean and average is rounded to whole milliseconds, half up
 *       (1000.5 becomes 1001). It is done on the exact fraction with integer arithmetic, never with doubles.</li>
 *   <li><b>single</b>: current is the last solve (a DNF if it was one); best is the fastest solve with a time;
 *       worst is the slowest solve with a time. If every solve is a DNF, best and worst are DNF.</li>
 *   <li><b>mo3</b>: the mean of 3 solves in a row. If any of the 3 is a DNF the mo3 is a DNF.
 *       Null with fewer than 3 solves. Best is found by scanning every window; DNF windows are skipped,
 *       and best is DNF only if every window is a DNF.</li>
 *   <li><b>Average of N</b> (used for ao100 and the session average): sort the N solves with DNFs counting as the
 *       slowest, drop {@code ceil(5% of N)} fastest and the same number of slowest, and take the mean of the rest.
 *       If a DNF is still among the rest (more DNFs than the trim count), the result is a DNF.</li>
 *   <li><b>ao100</b>: average of the last 100 solves, null with fewer than 100. Best is found by scanning every
 *       window of 100, with the same DNF rule as mo3.</li>
 *   <li><b>Session mean</b>: the mean of all solves that are not DNF; null if there are none.</li>
 *   <li><b>Session average</b>: the average of N over all solves of the session (N = the number of solves). With
 *       fewer than 3 solves nothing would be left after trimming, so it is null.</li>
 * </ul>
 *
 * <p>There is no ao5 and no ao12 (project constraint). The public methods are {@link #calculate} and {@link #trend}
 * (the mo3 and ao100 value after every solve, for the graph); the generic average-of-N logic is private, so no caller
 * can ask for another N.
 */
public final class StatsCalculator {
    private static final int MO3_SIZE = 3;
    private static final int AO100_SIZE = 100;
    /** Stand-in for a DNF while computing: larger than any real time, so a DNF sorts as the slowest. */
    private static final long DNF = Long.MAX_VALUE;

    private StatsCalculator() {
    }

    /** @param solves one session's solves, oldest first. Not modified. */
    public static SessionStats calculate(List<SolveTime> solves) {
        Objects.requireNonNull(solves, "solves");
        int n = solves.size();
        long[] times = new long[n];
        int dnfCount = 0;
        for (int i = 0; i < n; i++) {
            SolveTime solve = Objects.requireNonNull(solves.get(i), "solve at index " + i);
            if (solve.isDnf()) {
                times[i] = DNF;
                dnfCount++;
            } else {
                times[i] = solve.effectiveTimeMs();
            }
        }
        return new SessionStats(n, dnfCount, single(times),
                rolling(times, MO3_SIZE, false), rolling(times, AO100_SIZE, true),
                sessionMean(times), sessionAverage(times));
    }

    /**
     * The mo3 and ao100 after every solve, for the time trend graph (HOM-36). Element {@code i} of each list is the
     * window that ends with solve {@code i}, computed with exactly the same rules as {@link #calculate}; it is null
     * while there are not enough solves yet.
     *
     * @param solves one session's solves, oldest first. Not modified.
     */
    public static SessionTrend trend(List<SolveTime> solves) {
        long[] times = toTimes(solves);
        return new SessionTrend(window(times, MO3_SIZE, false), window(times, AO100_SIZE, true));
    }

    private static long[] toTimes(List<SolveTime> solves) {
        Objects.requireNonNull(solves, "solves");
        long[] times = new long[solves.size()];
        for (int i = 0; i < times.length; i++) {
            SolveTime solve = Objects.requireNonNull(solves.get(i), "solve at index " + i);
            times[i] = solve.isDnf() ? DNF : solve.effectiveTimeMs();
        }
        return times;
    }

    private static List<StatValue> window(long[] times, int size, boolean trimmed) {
        List<StatValue> values = new java.util.ArrayList<>(times.length);
        for (int end = 0; end < times.length; end++) {
            int start = end - size + 1;
            values.add(start < 0 ? null : value(trimmed ? average(times, start, size) : mean(times, start, size)));
        }
        return java.util.Collections.unmodifiableList(values);
    }

    // ---- single ----

    private static SessionStats.Single single(long[] times) {
        if (times.length == 0) {
            return new SessionStats.Single(null, null, null);
        }
        long fastest = DNF;
        long slowest = -1;
        for (long time : times) {
            if (time != DNF) {
                fastest = Math.min(fastest, time);
                slowest = Math.max(slowest, time);
            }
        }
        boolean everyoneDnf = fastest == DNF;
        return new SessionStats.Single(value(times[times.length - 1]),
                everyoneDnf ? StatValue.DNF : StatValue.time(fastest),
                everyoneDnf ? StatValue.DNF : StatValue.time(slowest));
    }

    // ---- mo3 and ao100 ----

    /** Latest window and best window of {@code size} solves. Null parts when there are fewer than {@code size}. */
    private static SessionStats.Rolling rolling(long[] times, int size, boolean trimmed) {
        if (times.length < size) {
            return new SessionStats.Rolling(null, null);
        }
        long best = DNF;
        long current = DNF;
        for (int start = 0; start + size <= times.length; start++) {
            current = trimmed ? average(times, start, size) : mean(times, start, size);
            best = Math.min(best, current); // DNF is the largest value, so any real window beats it
        }
        return new SessionStats.Rolling(value(current), value(best));
    }

    /** Mean of a window; a DNF anywhere makes it a DNF. */
    private static long mean(long[] times, int from, int size) {
        long sum = 0;
        for (int i = from; i < from + size; i++) {
            if (times[i] == DNF) {
                return DNF;
            }
            sum += times[i];
        }
        return roundHalfUp(sum, size);
    }

    /** Average of N: drop the fastest and slowest 5% (rounded up), mean of the rest; DNF if a DNF is left. */
    private static long average(long[] times, int from, int size) {
        long[] window = Arrays.copyOfRange(times, from, from + size);
        Arrays.sort(window); // DNF is Long.MAX_VALUE, so DNFs end up last, as the slowest
        int trim = trimCount(size);
        long sum = 0;
        for (int i = trim; i < size - trim; i++) {
            if (window[i] == DNF) {
                return DNF;
            }
            sum += window[i];
        }
        return roundHalfUp(sum, size - 2 * trim);
    }

    /** ceil(5% of n), in integers: (5 * n + 99) / 100. For 100 solves this is 5. */
    private static int trimCount(int n) {
        return (5 * n + 99) / 100;
    }

    // ---- session mean and average ----

    private static StatValue sessionMean(long[] times) {
        long sum = 0;
        int counted = 0;
        for (long time : times) {
            if (time != DNF) {
                sum += time;
                counted++;
            }
        }
        return counted == 0 ? null : StatValue.time(roundHalfUp(sum, counted));
    }

    private static StatValue sessionAverage(long[] times) {
        return times.length < 3 ? null : value(average(times, 0, times.length));
    }

    // ---- helpers ----

    private static StatValue value(long time) {
        return time == DNF ? StatValue.DNF : StatValue.time(time);
    }

    /** sum / count rounded half up, exactly, for non-negative sums: floor((2 * sum + count) / (2 * count)). */
    private static long roundHalfUp(long sum, int count) {
        return (2 * sum + count) / (2L * count);
    }
}
