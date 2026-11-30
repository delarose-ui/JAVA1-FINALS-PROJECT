package com.iacademy.cstimer.service;

import com.iacademy.cstimer.cube.Cube;
import com.iacademy.cstimer.response.ScrambleResponse;
import com.iacademy.cstimer.scramble.ScrambleGenerator;
import com.iacademy.cstimer.scramble.twophase.RandomStateScrambler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScrambleServiceImpl implements ScrambleService {
    private final ScrambleGenerator generator;
    private final RandomStateScrambler randomState;

    public ScrambleServiceImpl(ScrambleGenerator generator, RandomStateScrambler randomState) {
        this.generator = generator;
        this.randomState = randomState;
    }

    @Override
    public ScrambleResponse generate3x3(int length, String mode) {
        // Checked here, not left to the generator, so the caller gets a 400 in the starter's error format
        // instead of an unhandled IllegalArgumentException.
        if (length < ScrambleGenerator.MIN_LENGTH || length > ScrambleGenerator.MAX_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "length must be between "
                    + ScrambleGenerator.MIN_LENGTH + " and " + ScrambleGenerator.MAX_LENGTH);
        }
        String chosen = mode == null ? RANDOM_MOVE : mode;
        if (!chosen.equals(RANDOM_MOVE) && !chosen.equals(RANDOM_STATE)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "mode must be random-move or random-state");
        }
        if (chosen.equals(RANDOM_STATE)) {
            String scramble = randomState.tryGenerate();
            if (scramble != null) {
                return new ScrambleResponse(scramble, Cube.solved().apply(scramble).toFaceletString(), RANDOM_STATE);
            }
        }
        String scramble = generator.generate(length);
        return new ScrambleResponse(scramble, Cube.solved().apply(scramble).toFaceletString(), RANDOM_MOVE);
    }
}
