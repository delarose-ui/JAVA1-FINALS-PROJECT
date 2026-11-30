package com.iacademy.cstimer.entity;

import jakarta.persistence.*;

@Table(name = "user_settings")
@Entity
public class UserSettings {

    /** Shares the primary key with the owning user (user_settings.user_id). */
    @Id
    @Column(name = "user_id")
    private long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "inspection_enabled", nullable = false)
    private boolean inspectionEnabled = false;

    @Column(name = "hide_time_while_running", nullable = false)
    private boolean hideTimeWhileRunning = false;

    /** Decimal places shown for times: 2 or 3. */
    @Column(name = "time_precision", nullable = false)
    private int timePrecision = 2;

    /** Id of the active session. Plain column so deleting a session sets it to NULL in the database. */
    @Column(name = "active_session_id")
    private Long activeSessionId;

    public UserSettings() {}

    public UserSettings(User user) {
        this.user = user;
    }

    public long getUserId() { return userId; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public boolean isInspectionEnabled() { return inspectionEnabled; }
    public void setInspectionEnabled(boolean inspectionEnabled) { this.inspectionEnabled = inspectionEnabled; }
    public boolean isHideTimeWhileRunning() { return hideTimeWhileRunning; }
    public void setHideTimeWhileRunning(boolean hideTimeWhileRunning) { this.hideTimeWhileRunning = hideTimeWhileRunning; }
    public int getTimePrecision() { return timePrecision; }
    public void setTimePrecision(int timePrecision) { this.timePrecision = timePrecision; }
    public Long getActiveSessionId() { return activeSessionId; }
    public void setActiveSessionId(Long activeSessionId) { this.activeSessionId = activeSessionId; }
}
