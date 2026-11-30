package com.iacademy.cstimer.service;

import java.util.List;
import com.iacademy.cstimer.entity.SolveSession;
import com.iacademy.cstimer.entity.User;
import com.iacademy.cstimer.repository.SolveRepository;
import com.iacademy.cstimer.repository.SolveSessionRepository;
import com.iacademy.cstimer.repository.UserRepository;
import com.iacademy.cstimer.repository.UserSettingsRepository;
import com.iacademy.cstimer.request.SessionRequest;
import com.iacademy.cstimer.response.SessionResponse;
import com.iacademy.cstimer.util.FindAuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SessionServiceImpl implements SessionService {
    private final SolveSessionRepository sessions;
    private final SolveRepository solves;
    private final UserSettingsRepository settings;
    private final UserRepository users;
    private final FindAuthenticatedUser currentUser;

    public SessionServiceImpl(SolveSessionRepository sessions, SolveRepository solves,
                              UserSettingsRepository settings, UserRepository users, FindAuthenticatedUser currentUser) {
        this.sessions = sessions;
        this.solves = solves;
        this.settings = settings;
        this.users = users;
        this.currentUser = currentUser;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SessionResponse> list() {
        User user = currentUser.getAuthenticatedUser();
        // One count query per session. A user has a handful of sessions, so this stays simple on purpose.
        return sessions.findByUserIdOrderByIdAsc(user.getId()).stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public SessionResponse create(SessionRequest request) {
        User user = currentUser.getAuthenticatedUser();
        String name = request.getName().trim();
        requireNameFree(user.getId(), name);
        SolveSession session = sessions.save(new SolveSession(users.getReferenceById(user.getId()), name));
        return new SessionResponse(session.getId(), session.getName(), 0);
    }

    @Override
    @Transactional
    public SessionResponse rename(long id, SessionRequest request) {
        User user = currentUser.getAuthenticatedUser();
        SolveSession session = sessions.findByIdAndUserId(id, user.getId()).orElseThrow(SessionServiceImpl::notFound);
        String name = request.getName().trim();
        if (!name.equals(session.getName())) { // renaming to its own name is allowed and changes nothing
            requireNameFree(user.getId(), name);
            session.setName(name);
            sessions.save(session);
        }
        return toResponse(session);
    }

    @Override
    @Transactional
    public void delete(long id) {
        User user = currentUser.getAuthenticatedUser();
        List<SolveSession> owned = sessions.findByUserIdOrderByIdAsc(user.getId());
        SolveSession target = owned.stream().filter(s -> s.getId() == id).findFirst()
                .orElseThrow(SessionServiceImpl::notFound);
        if (owned.size() <= 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You must keep at least one session");
        }
        // Move the active session first, so the database's "SET NULL on delete" never has to clear it.
        settings.findById(user.getId()).ifPresent(userSettings -> {
            if (Long.valueOf(id).equals(userSettings.getActiveSessionId())) {
                long replacement = owned.stream().filter(s -> s.getId() != id).findFirst().orElseThrow().getId();
                userSettings.setActiveSessionId(replacement);
                settings.saveAndFlush(userSettings);
            }
        });
        // The solves of this session are removed by the foreign key's ON DELETE CASCADE (foreign_keys=on).
        sessions.delete(target);
    }

    private void requireNameFree(long userId, String name) {
        if (sessions.existsByUserIdAndName(userId, name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have a session named '" + name + "'");
        }
    }

    private SessionResponse toResponse(SolveSession session) {
        return new SessionResponse(session.getId(), session.getName(), solves.countBySessionId(session.getId()));
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found");
    }
}
