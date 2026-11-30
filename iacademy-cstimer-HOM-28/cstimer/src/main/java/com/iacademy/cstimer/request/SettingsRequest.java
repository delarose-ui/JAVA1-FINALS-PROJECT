package com.iacademy.cstimer.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code PUT /api/settings}. It replaces all settings, so the three options are required. {@code
 * activeSessionId} may be null (no active session; the frontend then uses the first session).
 */
public class SettingsRequest {
    @NotNull
    private Boolean inspectionEnabled;

    @NotNull
    private Boolean hideTimeWhileRunning;

    @NotNull @Min(value = 2, message = "must be 2 or 3") @Max(value = 3, message = "must be 2 or 3")
    private Integer timePrecision;

    private Long activeSessionId;

    public Boolean getInspectionEnabled() { return inspectionEnabled; }
    public void setInspectionEnabled(Boolean inspectionEnabled) { this.inspectionEnabled = inspectionEnabled; }
    public Boolean getHideTimeWhileRunning() { return hideTimeWhileRunning; }
    public void setHideTimeWhileRunning(Boolean hideTimeWhileRunning) { this.hideTimeWhileRunning = hideTimeWhileRunning; }
    public Integer getTimePrecision() { return timePrecision; }
    public void setTimePrecision(Integer timePrecision) { this.timePrecision = timePrecision; }
    public Long getActiveSessionId() { return activeSessionId; }
    public void setActiveSessionId(Long activeSessionId) { this.activeSessionId = activeSessionId; }
}
