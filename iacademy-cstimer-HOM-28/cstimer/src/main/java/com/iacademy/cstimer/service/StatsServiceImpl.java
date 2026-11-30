package com.iacademy.cstimer.service;

import java.util.List;
import com.iacademy.cstimer.entity.Solve;
import com.iacademy.cstimer.repository.SolveRepository;
import com.iacademy.cstimer.repository.SolveSessionRepository;
import com.iacademy.cstimer.response.TrendResponse;
import com.iacademy.cstimer.stats.SessionStats;
import com.iacademy.cstimer.stats.SessionTrend;
import com.iacademy.cstimer.stats.SolveTime;
import com.iacademy.cstimer.stats.StatValue;
import com.iacademy.cstimer.stats.StatsCalculator;
import com.iacademy.cstimer.util.FindAuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Loads a session's solves oldest first and hands them to {@link StatsCalculator}. No caching: a session of a few
 * thousand solves is calculated in a few milliseconds.
 */
@Service
public class StatsServiceImpl implements StatsService {
    private final SolveSessionRepository sessions;
    private final SolveRepository solves;
    private final FindAuthenticatedUser currentUser;

    public StatsServiceImpl(SolveSessionRepository sessions, SolveRepository solves, FindAuthenticatedUser currentUser) {
        this.sessions = sessions;
        this.solves = solves;
        this.currentUser = currentUser;
    }

    @Override
    @Transactional(readOnly = true)
    public SessionStats stats(long sessionId) {
        return StatsCalculator.calculate(toTimes(oldestFirst(sessionId)));
    }

    @Override
    @Transactional(readOnly = true)
    public TrendResponse trend(long sessionId) {
        List<Solve> found = oldestFirst(sessionId);
        SessionTrend trend = StatsCalculator.trend(toTimes(found));
        List<StatValue> times = found.stream()
                .map(s -> s.getEffectiveTimeMs() == null ? StatValue.DNF : StatValue.time(s.getEffectiveTimeMs()))
                .toList();
        return new TrendResponse(found.stream().map(Solve::getId).toList(), times, trend.mo3(), trend.ao100());
    }

    private List<Solve> oldestFirst(long sessionId) {
        long userId = currentUser.getAuthenticatedUser().getId();
        sessions.findByIdAndUserId(sessionId, userId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found"));
        return solves.findBySessionIdOrderBySolvedAtAscIdAsc(sessionId);
    }

    private static List<SolveTime> toTimes(List<Solve> found) {
        return found.stream().map(s -> new SolveTime(s.getTimeMs(), s.getPenalty())).toList();
    }
}
