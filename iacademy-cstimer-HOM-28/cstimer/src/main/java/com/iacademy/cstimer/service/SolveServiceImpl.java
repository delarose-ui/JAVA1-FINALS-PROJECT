package com.iacademy.cstimer.service;

import java.util.Date;
import java.util.List;
import com.iacademy.cstimer.entity.Penalty;
import com.iacademy.cstimer.entity.Solve;
import com.iacademy.cstimer.entity.SolveSession;
import com.iacademy.cstimer.entity.User;
import com.iacademy.cstimer.repository.SolveRepository;
import com.iacademy.cstimer.repository.SolveSessionRepository;
import com.iacademy.cstimer.request.SolveRequest;
import com.iacademy.cstimer.request.SolveUpdateRequest;
import com.iacademy.cstimer.response.SolveResponse;
import com.iacademy.cstimer.util.FindAuthenticatedUser;
import com.iacademy.cstimer.util.ResponseMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SolveServiceImpl implements SolveService {
    static final int DEFAULT_LIMIT = 100;
    static final int MAX_LIMIT = 500;

    private final SolveSessionRepository sessions;
    private final SolveRepository solves;
    private final FindAuthenticatedUser currentUser;

    public SolveServiceImpl(SolveSessionRepository sessions, SolveRepository solves, FindAuthenticatedUser currentUser) {
        this.sessions = sessions;
        this.solves = solves;
        this.currentUser = currentUser;
    }

    @Override
    @Transactional
    public SolveResponse create(long sessionId, SolveRequest request) {
        SolveSession session = ownedSession(sessionId);
        Date solvedAt = request.getSolvedAt() == null ? new Date() : Date.from(request.getSolvedAt());
        Solve solve = new Solve(session, request.getTimeMs(), request.getScramble().trim(), solvedAt);
        solve.setPenalty(request.getPenalty() == null ? Penalty.NONE : request.getPenalty());
        solve.setComment(blankToNull(request.getComment()));
        return ResponseMapper.solve(solves.save(solve), sessionId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SolveResponse> list(long sessionId, Integer limit, Long before) {
        int pageSize = limit == null ? DEFAULT_LIMIT : limit;
        if (pageSize < 1 || pageSize > MAX_LIMIT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "limit must be between 1 and " + MAX_LIMIT);
        }
        ownedSession(sessionId);
        var page = PageRequest.of(0, pageSize);
        List<Solve> found;
        if (before == null) {
            found = solves.findNewestFirst(sessionId, page);
        } else {
            // The cursor must be a solve of this same session, so it cannot be used to probe other users' data.
            Solve cursor = solves.findByIdAndSessionId(before, sessionId).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.BAD_REQUEST, "before must be the id of a solve in this session"));
            found = solves.findNewestFirstAfter(sessionId, cursor.getSolvedAt(), cursor.getId(), page);
        }
        return found.stream().map(solve -> ResponseMapper.solve(solve, sessionId)).toList();
    }

    @Override
    @Transactional
    public SolveResponse update(long solveId, SolveUpdateRequest request) {
        if (!request.hasPenalty() && !request.hasComment()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Send a penalty and/or a comment to change");
        }
        if (request.hasPenalty() && request.getPenalty() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "penalty must be NONE, PLUS_TWO or DNF");
        }
        Solve solve = ownedSolve(solveId);
        if (request.hasPenalty()) {
            solve.setPenalty(request.getPenalty());
        }
        if (request.hasComment()) {
            solve.setComment(blankToNull(request.getComment()));
        }
        Solve saved = solves.save(solve);
        return ResponseMapper.solve(saved, saved.getSession().getId());
    }

    @Override
    @Transactional
    public void delete(long solveId) {
        solves.delete(ownedSolve(solveId));
    }

    @Override
    @Transactional
    public void reset(long sessionId) {
        ownedSession(sessionId);
        solves.deleteAllBySessionId(sessionId);
    }

    private Solve ownedSolve(long solveId) {
        User user = currentUser.getAuthenticatedUser();
        return solves.findByIdAndSessionUserId(solveId, user.getId()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Solve not found"));
    }

    private SolveSession ownedSession(long sessionId) {
        User user = currentUser.getAuthenticatedUser();
        return sessions.findByIdAndUserId(sessionId, user.getId()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found"));
    }

    private static String blankToNull(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }
}
