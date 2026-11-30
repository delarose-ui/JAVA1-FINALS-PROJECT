package com.iacademy.cstimer.service;

import com.iacademy.cstimer.cube.Cube;
import com.iacademy.cstimer.response.ScrambleResponse;
import com.iacademy.cstimer.scramble.ScrambleGenerator;
import com.iacademy.cstimer.scramble.twophase.RandomStateScrambler;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;

// HOM-20: the scramble service. No Spring context needed; the generator is seeded so the tests are deterministic.
class ScrambleServiceTests {

    private final ScrambleService service = new ScrambleServiceImpl(new ScrambleGenerator(42), RandomStateScrambler.failed());

    @Test void defaultLengthScrambleHasTwentyMoves() {
        ScrambleResponse response = service.generate3x3(20);
        assertThat(response.scramble().split(" ")).hasSize(20);
    }

    @Test void everyAllowedLengthIsHonoured() {
        for (int length = 15; length <= 30; length++) {
            assertThat(service.generate3x3(length).scramble().split(" ")).hasSize(length);
        }
    }

    @Test void faceletsAreFiftyFourCharactersOfTheCubeAfterTheScramble() {
        for (int i = 0; i < 200; i++) {
            ScrambleResponse response = service.generate3x3(15 + (i % 16));
            assertThat(response.facelets()).hasSize(54);
            assertThat(response.facelets()).isEqualTo(Cube.solved().apply(response.scramble()).toFaceletString());
            assertThat(response.facelets()).isNotEqualTo(Cube.SOLVED);
            // fromFaceletString checks that only U R F D L B appear, nine times each.
            assertThatCode(() -> Cube.fromFaceletString(response.facelets())).doesNotThrowAnyException();
        }
    }

    @Test void scrambleIsSpaceSeparatedNotation() {
        for (int i = 0; i < 100; i++) {
            assertThat(service.generate3x3(20).scramble()).matches("^[URFDLB][2']?( [URFDLB][2']?)*$");
        }
    }

    @Test void sameSeedGivesTheSameResponse() {
        ScrambleResponse a = new ScrambleServiceImpl(new ScrambleGenerator(7), RandomStateScrambler.failed()).generate3x3(25);
        ScrambleResponse b = new ScrambleServiceImpl(new ScrambleGenerator(7), RandomStateScrambler.failed()).generate3x3(25);
        assertThat(a).isEqualTo(b);
    }

    @Test void lengthOutsideFifteenToThirtyIsABadRequest() {
        for (int length : new int[] {Integer.MIN_VALUE, -1, 0, 14, 31, 99, Integer.MAX_VALUE}) {
            assertThatThrownBy(() -> service.generate3x3(length))
                    .isInstanceOf(ResponseStatusException.class)
                    .satisfies(error -> {
                        ResponseStatusException e = (ResponseStatusException) error;
                        assertThat(e.getStatusCode().value()).isEqualTo(400);
                        assertThat(e.getReason()).contains("15").contains("30");
                    });
        }
    }

    // ---- HOM-44: random-state mode ----

    @Test void randomStateScrambleReachesItsFaceletsAndIsAtMost25Moves() {
        ScrambleService withSolver = new ScrambleServiceImpl(new ScrambleGenerator(1), new RandomStateScrambler(Runnable::run));
        for (int i = 0; i < 20; i++) {
            ScrambleResponse response = withSolver.generate3x3(20, "random-state");
            assertThat(response.mode()).isEqualTo("random-state");
            assertThat(response.scramble().split(" ").length).isLessThanOrEqualTo(25);
            assertThat(response.facelets()).isEqualTo(Cube.solved().apply(response.scramble()).toFaceletString());
        }
    }

    @Test void randomStateFallsBackToRandomMoveWhileBuildingOrAfterAFailure() {
        for (RandomStateScrambler unavailable : new RandomStateScrambler[] {RandomStateScrambler.failed(), RandomStateScrambler.stillBuilding()}) {
            ScrambleResponse response = new ScrambleServiceImpl(new ScrambleGenerator(3), unavailable).generate3x3(20, "random-state");
            assertThat(response.mode()).isEqualTo("random-move");
            assertThat(response.scramble().split(" ")).hasSize(20);
        }
    }

    @Test void defaultModeIsRandomMove() {
        assertThat(service.generate3x3(20).mode()).isEqualTo("random-move");
    }

    @Test void unknownModeIs400() {
        assertThatThrownBy(() -> service.generate3x3(20, "random-ish"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("mode must be random-move or random-state");
    }
}
