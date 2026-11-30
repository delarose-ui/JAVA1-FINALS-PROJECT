package com.iacademy.cstimer.stats;

/**
 * Everything the stats panel shows for one session. Any {@code StatValue} field is {@code null} when there are not
 * enough solves for it. There is deliberately no ao5 and no ao12: this project only has single, mo3 and ao100.
 *
 * @param count          number of solves, DNFs included
 * @param dnfCount       how many of them are DNF
 * @param single         last, best and worst single
 * @param mo3            mean of 3: the latest window and the best window
 * @param ao100          average of 100: the latest window and the best window
 * @param sessionMean    mean of all solves that are not DNF
 * @param sessionAverage trimmed average of all solves in the session
 */
public record SessionStats(int count, int dnfCount, Single single, Rolling mo3, Rolling ao100,
                           StatValue sessionMean, StatValue sessionAverage) {

    /** Single solves. {@code worst} ignores DNFs, so it is the slowest solve that has a time. */
    public record Single(StatValue current, StatValue best, StatValue worst) {
    }

    /** A statistic over a window of the most recent solves, and the best such window of the whole session. */
    public record Rolling(StatValue current, StatValue best) {
    }
}
