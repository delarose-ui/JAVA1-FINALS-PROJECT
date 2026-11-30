package com.iacademy.cstimer.scramble.twophase;

import java.util.Random;
import com.iacademy.cstimer.cube.Cube;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

// HOM-44: random-state scrambles. Plain Java; the solver's tables are built once for the whole class.
class TwoPhaseSolverTests {
    private static final String[] NAMES = {
            "U", "U2", "U'", "R", "R2", "R'", "F", "F2", "F'", "D", "D2", "D'", "L", "L2", "L'", "B", "B2", "B'"};
    private static TwoPhaseSolver solver;

    @BeforeAll static void buildTables() {
        long start = System.nanoTime();
        solver = new TwoPhaseSolver();
        System.out.println("Two-phase tables built in " + (System.nanoTime() - start) / 1_000_000 + " ms");
    }

    @Test void everyCubieMoveMatchesTheStickerModel() {
        // Ties the cubie model to the Cube model that HOM-18 verified against Kociemba's reference position.
        for (int m = 0; m < 18; m++) {
            assertThat(CubieCube.MOVES[m].toFaceletString()).as(NAMES[m])
                    .isEqualTo(Cube.solved().apply(NAMES[m]).toFaceletString());
        }
        assertThat(new CubieCube().toFaceletString()).isEqualTo(Cube.SOLVED);
    }

    @Test void coordinatesRoundTrip() {
        for (int i = 0; i < TwoPhaseSolver.N_TWIST; i++) { CubieCube c = new CubieCube(); c.setTwist(i); assertThat(c.twist()).isEqualTo(i); }
        for (int i = 0; i < TwoPhaseSolver.N_FLIP; i++) { CubieCube c = new CubieCube(); c.setFlip(i); assertThat(c.flip()).isEqualTo(i); }
        for (int i = 0; i < TwoPhaseSolver.N_SLICE; i++) { CubieCube c = new CubieCube(); c.setSlice(i); assertThat(c.slice()).isEqualTo(i); }
        for (int i = 0; i < TwoPhaseSolver.N_PERM8; i += 7) { CubieCube c = new CubieCube(); c.setCornerPerm(i); assertThat(c.cornerPerm()).isEqualTo(i); }
        for (int i = 0; i < TwoPhaseSolver.N_SLICE_PERM; i++) { CubieCube c = new CubieCube(); c.setSlicePerm(i); assertThat(c.slicePerm()).isEqualTo(i); }
        CubieCube solved = new CubieCube();
        assertThat(new int[] {solved.twist(), solved.flip(), solved.slice(), solved.cornerPerm(), solved.udEdgePerm(), solved.slicePerm()})
                .containsOnly(0);
    }

    @Test void randomCubesAreValidAndPermutationParitiesMatch() {
        Random random = new Random(1);
        for (int i = 0; i < 200; i++) {
            CubieCube c = CubieCube.random(random);
            assertThat(CubieCube.parity(c.cp)).isEqualTo(CubieCube.parity(c.ep));
            assertThatCode(() -> Cube.fromFaceletString(c.toFaceletString())).doesNotThrowAnyException();
        }
    }

    @Test void solvesKnownScrambles() {
        String[] scrambles = {"R", "R U R' U'", "F2 B2 L2 R2 U2 D2", "R U2 D' B D'", "L2 F' U R2 D B' L U2 F R' D2 B"};
        for (String scramble : scrambles) {
            CubieCube cube = new CubieCube();
            for (String move : scramble.split(" ")) cube = cube.move(java.util.Arrays.asList(NAMES).indexOf(move));
            String found = solver.scrambleFor(cube, 22, Long.MAX_VALUE);
            assertThat(Cube.solved().apply(found).toFaceletString()).as(scramble).isEqualTo(Cube.solved().apply(scramble).toFaceletString());
        }
    }

    @Test void thousandRandomStateScramblesApplyCleanlyAndAreAtMost25Moves() {
        Random random = new Random(20261130);
        long slowest = 0;
        int longest = 0;
        for (int i = 0; i < 1000; i++) {
            CubieCube cube = CubieCube.random(random);
            long start = System.nanoTime();
            String scramble = solver.scrambleFor(cube, 22, start + 200_000_000L);
            if (scramble == null) scramble = solver.scrambleFor(cube, 25, Long.MAX_VALUE);
            slowest = Math.max(slowest, System.nanoTime() - start);
            String[] moves = scramble.split(" ");
            longest = Math.max(longest, moves.length);
            assertThat(moves.length).isLessThanOrEqualTo(25);
            assertThat(scramble).matches("^[URFDLB][2']?( [URFDLB][2']?)*$");
            assertThat(Cube.solved().apply(scramble).toFaceletString()).isEqualTo(cube.toFaceletString());
        }
        System.out.println("1000 random-state scrambles: longest " + longest + " moves, slowest " + slowest / 1_000_000 + " ms");
    }

    @Test void typicalScrambleIsFastAfterWarmUp() {
        Random random = new Random(7);
        for (int i = 0; i < 20; i++) solver.randomStateScramble(random, 22, System.nanoTime() + 500_000_000L);
        long start = System.nanoTime();
        int n = 50;
        for (int i = 0; i < n; i++) {
            assertThat(solver.randomStateScramble(random, 22, System.nanoTime() + 200_000_000L)).isNotNull();
        }
        long averageMs = (System.nanoTime() - start) / n / 1_000_000;
        assertThat(averageMs).as("average ms per scramble").isLessThan(200);
    }
}
