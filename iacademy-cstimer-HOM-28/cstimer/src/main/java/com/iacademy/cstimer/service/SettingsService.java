package com.iacademy.cstimer.service;

import com.iacademy.cstimer.request.SettingsRequest;
import com.iacademy.cstimer.response.SettingsResponse;

/** The logged-in user's settings row. */
public interface SettingsService {
    /** Returns the settings, creating the row with defaults if an older account has none. */
    SettingsResponse get();

    /** Replaces the settings. 404 if {@code activeSessionId} is not one of the user's sessions. */
    SettingsResponse update(SettingsRequest request);
}
