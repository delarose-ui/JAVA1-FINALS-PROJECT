package com.iacademy.cstimer.response;

import java.time.Instant;
import com.iacademy.cstimer.entity.Penalty;

/**
 * A saved solve. {@code timeMs} is the raw time; {@code effectiveTimeMs} is what the timer shows and what statistics
 * use: {@code timeMs + 2000} for PLUS_TWO, and {@code null} for DNF.
 */
public record SolveResponse(long id, long sessionId, long timeMs, Penalty penalty, Long effectiveTimeMs,
                            String scramble, String comment, Instant solvedAt) {
}
