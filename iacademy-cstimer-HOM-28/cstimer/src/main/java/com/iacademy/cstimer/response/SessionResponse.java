package com.iacademy.cstimer.response;

/** A practice session as the frontend lists it in the session dropdown. */
public record SessionResponse(long id, String name, long solveCount) {
}
