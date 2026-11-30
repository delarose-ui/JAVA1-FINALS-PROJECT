package com.iacademy.cstimer.service;

import com.iacademy.cstimer.entity.SolveSession;
import com.iacademy.cstimer.entity.User;
import com.iacademy.cstimer.entity.UserSettings;
import com.iacademy.cstimer.repository.SolveSessionRepository;
import com.iacademy.cstimer.repository.UserRepository;
import com.iacademy.cstimer.repository.UserSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gives a user the rows every timer account needs: a first session and a settings row pointing at it. */
@Service
public class UserDefaultsService {
    public static final String DEFAULT_SESSION_NAME = "Session 1";

    private final UserRepository users;
    private final SolveSessionRepository sessions;
    private final UserSettingsRepository settings;

    public UserDefaultsService(UserRepository users, SolveSessionRepository sessions, UserSettingsRepository settings) {
        this.users = users;
        this.sessions = sessions;
        this.settings = settings;
    }

    /**
     * Creates "Session 1" and the settings row for the user. Does nothing if the settings row already exists,
     * so it is safe to call again. Joins the caller's transaction (registration), so a failure rolls back everything.
     */
    @Transactional
    public void createFor(User user) {
        if (settings.existsById(user.getId())) return;
        User owner = users.getReferenceById(user.getId());
        SolveSession session = sessions.save(new SolveSession(owner, DEFAULT_SESSION_NAME));
        UserSettings userSettings = new UserSettings(owner);
        userSettings.setActiveSessionId(session.getId());
        settings.save(userSettings);
    }
}
