package com.iacademy.cstimer.request;

import com.iacademy.cstimer.entity.Penalty;
import jakarta.validation.constraints.Size;

/**
 * Body for changing a saved solve. Only {@code penalty} and {@code comment} can change; the raw time, scramble and
 * date never do. Each field is optional, but at least one must be present. The class remembers which fields were
 * actually sent, because {@code "comment": null} (clear the comment) is different from leaving the comment out.
 */
public class SolveUpdateRequest {
    private Penalty penalty;
    private boolean penaltyPresent;

    @Size(max = 255)
    private String comment;
    private boolean commentPresent;

    public Penalty getPenalty() { return penalty; }
    public void setPenalty(Penalty penalty) {
        this.penalty = penalty;
        this.penaltyPresent = true;
    }

    public String getComment() { return comment; }
    public void setComment(String comment) {
        this.comment = comment;
        this.commentPresent = true;
    }

    public boolean hasPenalty() { return penaltyPresent; }
    public boolean hasComment() { return commentPresent; }
}
