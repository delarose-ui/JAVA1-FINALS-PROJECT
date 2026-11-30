package com.iacademy.cstimer.response;

/** The logged-in user's timer settings. */
public record SettingsResponse(boolean inspectionEnabled, boolean hideTimeWhileRunning, int timePrecision,
                               Long activeSessionId) {
}
