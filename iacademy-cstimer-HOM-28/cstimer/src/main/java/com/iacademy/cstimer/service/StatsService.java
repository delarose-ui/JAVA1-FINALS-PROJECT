package com.iacademy.cstimer.service;

import com.iacademy.cstimer.response.TrendResponse;
import com.iacademy.cstimer.stats.SessionStats;

/** Statistics for one of the logged-in user's sessions. Another user's session returns 404. */
public interface StatsService {
    SessionStats stats(long sessionId);

    TrendResponse trend(long sessionId);
}
