package com.iacademy.cstimer.entity;

import jakarta.persistence.*;

import java.util.Date;

@Table(name = "solves")
@Entity
public class Solve {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(nullable = false)
    private long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false, updatable = false)
    private SolveSession session;

    /** Raw time in milliseconds, without the +2 penalty. */
    @Column(name = "time_ms", nullable = false)
    private long timeMs;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Penalty penalty = Penalty.NONE;

    @Column(nullable = false)
    private String scramble;

    @Column
    private String comment;

    @Column(name = "solved_at", nullable = false)
    private Date solvedAt;

    public Solve() {}

    public Solve(SolveSession session, long timeMs, String scramble, Date solvedAt) {
        this.session = session;
        this.timeMs = timeMs;
        this.scramble = scramble;
        this.solvedAt = solvedAt;
    }

    /** Time used for display and statistics: raw time plus 2000 ms for PLUS_TWO. DNF has no effective time. */
    public Long getEffectiveTimeMs() {
        return switch (penalty) {
            case NONE -> timeMs;
            case PLUS_TWO -> timeMs + 2000;
            case DNF -> null;
        };
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public SolveSession getSession() { return session; }
    public void setSession(SolveSession session) { this.session = session; }
    public long getTimeMs() { return timeMs; }
    public void setTimeMs(long timeMs) { this.timeMs = timeMs; }
    public Penalty getPenalty() { return penalty; }
    public void setPenalty(Penalty penalty) { this.penalty = penalty; }
    public String getScramble() { return scramble; }
    public void setScramble(String scramble) { this.scramble = scramble; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public Date getSolvedAt() { return solvedAt; }
    public void setSolvedAt(Date solvedAt) { this.solvedAt = solvedAt; }
}
