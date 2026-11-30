package com.iacademy.cstimer.service;

import java.util.List;
import com.iacademy.cstimer.request.SolveRequest;
import com.iacademy.cstimer.request.SolveUpdateRequest;
import com.iacademy.cstimer.response.SolveResponse;

/** Solves inside the logged-in user's sessions. Another user's session behaves as if it did not exist (404). */
public interface SolveService {
    /** Saves a solve in the session. 404 if the session is not the user's. */
    SolveResponse create(long sessionId, SolveRequest request);

    /**
     * Lists the session's solves, newest first. {@code limit} defaults to 100 (allowed 1 to 500). {@code before} is
     * the id of the last solve of the previous page; only older solves are returned. 404 if the session is not the
     * user's, 400 if {@code limit} is out of range or {@code before} is not a solve of this session.
     */
    List<SolveResponse> list(long sessionId, Integer limit, Long before);

    /**
     * Changes the penalty and/or comment of a solve. The raw time is never changed. 404 if the solve is not the
     * user's; 400 if the body has neither field, or a null penalty. A null or blank comment clears the comment.
     */
    SolveResponse update(long solveId, SolveUpdateRequest request);

    /** Deletes one solve. 404 if it is not the user's. */
    void delete(long solveId);

    /** Deletes every solve of the session but keeps the session itself ("reset session"). 404 if not the user's. */
    void reset(long sessionId);
}
