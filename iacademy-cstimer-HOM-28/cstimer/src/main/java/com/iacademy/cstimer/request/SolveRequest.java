package com.iacademy.cstimer.request;

import java.time.Instant;
import com.iacademy.cstimer.entity.Penalty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body for saving a solve. Callers can set only these fields: never the id, the session (it comes from the URL) or
 * the owner. {@code penalty} defaults to NONE and {@code solvedAt} to the time of the request.
 */
public class SolveRequest {
    /** Raw time in milliseconds, 1 ms to 24 hours. The +2 penalty is not added here. */
    @NotNull @Min(1) @Max(86_400_000)
    private Long timeMs;

    @NotBlank @Size(max = 500)
    private String scramble;

    @Size(max = 255)
    private String comment;

    private Penalty penalty;

    private Instant solvedAt;

    public Long getTimeMs() { return timeMs; }
    public void setTimeMs(Long timeMs) { this.timeMs = timeMs; }
    public String getScramble() { return scramble; }
    public void setScramble(String scramble) { this.scramble = scramble; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public Penalty getPenalty() { return penalty; }
    public void setPenalty(Penalty penalty) { this.penalty = penalty; }
    public Instant getSolvedAt() { return solvedAt; }
    public void setSolvedAt(Instant solvedAt) { this.solvedAt = solvedAt; }
}
