package com.iacademy.cstimer.service;

import com.iacademy.cstimer.response.ScrambleResponse;

public interface ScrambleService {
    String RANDOM_MOVE = "random-move";
    String RANDOM_STATE = "random-state";

    /**
     * Generates a random-move 3x3 scramble and the cube state it produces.
     *
     * @param length number of moves, 15 to 30
     * @throws org.springframework.web.server.ResponseStatusException with status 400 if the length is out of range
     */
    default ScrambleResponse generate3x3(int length) {
        return generate3x3(length, RANDOM_MOVE);
    }

    /**
     * Generates a 3x3 scramble. {@code mode} is {@value #RANDOM_MOVE} (uses {@code length}) or {@value #RANDOM_STATE}
     * (every position equally likely, at most 25 moves; {@code length} is ignored). Random-state falls back to
     * random-move while the solver is not ready.
     *
     * @throws org.springframework.web.server.ResponseStatusException 400 for a length out of range or an unknown mode
     */
    ScrambleResponse generate3x3(int length, String mode);
}
