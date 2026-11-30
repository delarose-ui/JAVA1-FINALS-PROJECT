package com.iacademy.cstimer.service;

import java.util.List;
import com.iacademy.cstimer.request.SessionRequest;
import com.iacademy.cstimer.response.SessionResponse;

/** Practice sessions of the logged-in user. Another user's session behaves as if it did not exist (404). */
public interface SessionService {
    /** The user's sessions, oldest first, each with its solve count. */
    List<SessionResponse> list();

    /** Creates a session. 409 if the user already has one with this name. */
    SessionResponse create(SessionRequest request);

    /** Renames a session. 404 if it is not the user's, 409 if the name is taken by another of their sessions. */
    SessionResponse rename(long id, SessionRequest request);

    /**
     * Deletes a session and its solves. 404 if it is not the user's; 400 if it is their last session. If it was the
     * active session, the active session moves to another one.
     */
    void delete(long id);
}
