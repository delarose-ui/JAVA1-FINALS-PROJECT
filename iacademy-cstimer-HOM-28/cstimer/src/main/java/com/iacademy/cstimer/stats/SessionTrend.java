package com.iacademy.cstimer.stats;

import java.util.List;

/**
 * The rolling statistics after every solve of a session, for the time trend graph. Both lists have one element per
 * solve (oldest first); an element is {@code null} while there are not enough solves for that window. There is no
 * ao5 and no ao12.
 *
 * @param mo3   the mean of 3 ending at each solve
 * @param ao100 the average of 100 ending at each solve
 */
public record SessionTrend(List<StatValue> mo3, List<StatValue> ao100) {
}
