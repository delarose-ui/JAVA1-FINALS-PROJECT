package com.iacademy.cstimer.response;

/**
 * A scramble and the cube it produces. {@code facelets} is the 54-character state after applying the scramble to a
 * solved cube (faces in the order U R F D L B), so the frontend can draw the preview without any cube logic.
 * {@code mode} says how it was made: {@code random-move} or {@code random-state} (HOM-44). A random-state request
 * answers with {@code random-move} while the solver's tables are still being built, or if building them failed.
 */
public record ScrambleResponse(String scramble, String facelets, String mode) {
}
