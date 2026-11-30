package com.iacademy.cstimer.response;

import java.util.List;
import com.iacademy.cstimer.stats.StatValue;

/**
 * Data for the time trend graph: one element per solve, oldest first, in all four lists. {@code times} is each
 * solve's effective time (or a DNF); {@code mo3} and {@code ao100} are the windows ending at that solve, or null while
 * there are not enough solves. There is no ao5 and no ao12.
 */
public record TrendResponse(List<Long> solveIds, List<StatValue> times, List<StatValue> mo3, List<StatValue> ao100) {
}
