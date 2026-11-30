package com.iacademy.cstimer.util;

import java.time.Instant;
import com.iacademy.cstimer.entity.Solve;
import com.iacademy.cstimer.entity.User;
import com.iacademy.cstimer.response.SolveResponse;
import com.iacademy.cstimer.response.UserResponse;

// Response DTOs deliberately exclude passwords and entity relationships.
public final class ResponseMapper {
    private ResponseMapper() {}
    public static UserResponse user(User user) {
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail());
    }
    /** The session id is passed in so the lazy {@code solve.getSession()} proxy is never touched outside a transaction. */
    public static SolveResponse solve(Solve solve, long sessionId) {
        return new SolveResponse(solve.getId(), sessionId, solve.getTimeMs(), solve.getPenalty(),
                solve.getEffectiveTimeMs(), solve.getScramble(), solve.getComment(),
                Instant.ofEpochMilli(solve.getSolvedAt().getTime()));
    }
}
