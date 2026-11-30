package com.iacademy.cstimer.service;

import com.iacademy.cstimer.entity.User;
import com.iacademy.cstimer.entity.UserSettings;
import com.iacademy.cstimer.repository.SolveSessionRepository;
import com.iacademy.cstimer.repository.UserRepository;
import com.iacademy.cstimer.repository.UserSettingsRepository;
import com.iacademy.cstimer.request.SettingsRequest;
import com.iacademy.cstimer.response.SettingsResponse;
import com.iacademy.cstimer.util.FindAuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SettingsServiceImpl implements SettingsService {
    private final UserSettingsRepository settings;
    private final SolveSessionRepository sessions;
    private final UserRepository users;
    private final FindAuthenticatedUser currentUser;

    public SettingsServiceImpl(UserSettingsRepository settings, SolveSessionRepository sessions, UserRepository users,
                               FindAuthenticatedUser currentUser) {
        this.settings = settings;
        this.sessions = sessions;
        this.users = users;
        this.currentUser = currentUser;
    }

    @Override
    @Transactional
    public SettingsResponse get() {
        return toResponse(findOrCreate(currentUser.getAuthenticatedUser()));
    }

    @Override
    @Transactional
    public SettingsResponse update(SettingsRequest request) {
        User user = currentUser.getAuthenticatedUser();
        Long active = request.getActiveSessionId();
        if (active != null && sessions.findByIdAndUserId(active, user.getId()).isEmpty()) {
            // Same answer as for a session id that does not exist: another user's ids are never confirmed.
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found");
        }
        UserSettings row = findOrCreate(user);
        row.setInspectionEnabled(request.getInspectionEnabled());
        row.setHideTimeWhileRunning(request.getHideTimeWhileRunning());
        row.setTimePrecision(request.getTimePrecision());
        row.setActiveSessionId(active);
        return toResponse(settings.save(row));
    }

    /** Older accounts (created before HOM-13) may have no settings row: create one with the schema's defaults. */
    private UserSettings findOrCreate(User user) {
        return settings.findById(user.getId()).orElseGet(() -> {
            UserSettings row = new UserSettings(users.getReferenceById(user.getId()));
            sessions.findByUserIdOrderByIdAsc(user.getId()).stream().findFirst()
                    .ifPresent(first -> row.setActiveSessionId(first.getId()));
            return settings.save(row);
        });
    }

    private static SettingsResponse toResponse(UserSettings row) {
        return new SettingsResponse(row.isInspectionEnabled(), row.isHideTimeWhileRunning(), row.getTimePrecision(),
                row.getActiveSessionId());
    }
}
