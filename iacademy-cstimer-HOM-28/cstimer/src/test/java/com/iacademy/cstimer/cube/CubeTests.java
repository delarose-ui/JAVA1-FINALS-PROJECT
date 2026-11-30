package com.iacademy.cstimer.cube;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

// HOM-18: the plain-Java cube model. No Spring context needed, so these tests run in milliseconds.
class CubeTests {

    // Published test vector from the PyPI "kociemba" package (Herbert Kociemba's two-phase solver): this cube
    // position is solved by this move sequence. Our move tables must agree with Kociemba's conventions exactly.
    private static final String KOCIEMBA_POSITION = "DRLUUBFBRBLURRLRUBLRDDFDLFUFUFFDBRDUBRUFLLFDDBFLUBLRBD";
    private static final String KOCIEMBA_SOLUTION = "D2 R' D' F2 B D R2 D2 R' F2 D' F2 U' B2 L2 U2 D R2 U";

    /** Reverses an algorithm: last move first, each move inverted. */
    private static String inverseOf(String algorithm) {
        List<String> moves = new ArrayList<>(Arrays.asList(algorithm.trim().split("\\s+")));
        Collections.reverse(moves);
        return moves.stream().map(m -> Move.parse(m).inverse().notation()).collect(Collectors.joining(" "));
    }

    private static Cube repeat(Cube start, String algorithm, int times) {
        Cube cube = start;
        for (int i = 0; i < times; i++) {
            cube = cube.apply(algorithm);
        }
        return cube;
    }

    // ---- Solved cube and face layout ----

    @Test void solvedCubeHasTheStandardFaceletString() {
        assertThat(Cube.solved().toFaceletString()).isEqualTo("UUUUUUUUURRRRRRRRRFFFFFFFFFDDDDDDDDDLLLLLLLLLBBBBBBBBB");
        assertThat(Cube.solved().isSolved()).isTrue();
    }

    @Test void moveEnumHasTheEighteenMovesInTheDocumentedOrder() {
        String notations = Arrays.stream(Move.values()).map(Move::notation).collect(Collectors.joining(" "));
        assertThat(notations).isEqualTo("U U' U2 R R' R2 F F' F2 D D' D2 L L' L2 B B' B2");
    }

    @Test void everyMoveNotationParsesBackToTheSameMove() {
        for (Move move : Move.values()) {
            assertThat(Move.parse(move.notation())).as("parse " + move.notation()).isEqualTo(move);
            assertThat(move.inverse().inverse()).as("inverse of inverse of " + move.notation()).isEqualTo(move);
        }
    }

    // ---- Acceptance criteria ----

    @Test void aMoveRepeatedFourTimesOrTwiceForHalfTurnsReturnsTheSolvedCube() {
        for (Move move : Move.values()) {
            int times = move.quarterTurns() == 2 ? 2 : 4;
            Cube cube = Cube.solved();
            for (int i = 1; i <= times; i++) {
                cube = cube.apply(move);
                // The cube really changes after every move except the last one, which restores it.
                assertThat(cube.isSolved()).as(move.notation() + " applied " + i + " time(s)").isEqualTo(i == times);
            }
        }
    }

    @Test void aMoveFollowedByItsInverseReturnsTheSolvedCube() {
        for (Move move : Move.values()) {
            assertThat(Cube.solved().apply(move).apply(move.inverse()).isSolved()).as(move.notation()).isTrue();
        }
    }

    @Test void aMoveFollowedByItsInverseRestoresAScrambledCubeToo() {
        Cube scrambled = Cube.solved().apply("R U2 F' D L2 B U' R2");
        for (Move move : Move.values()) {
            assertThat(scrambled.apply(move).apply(move.inverse())).as(move.notation()).isEqualTo(scrambled);
        }
    }

    @Test void theSexyMoveRepeatedSixTimesReturnsTheSolvedCube() {
        assertThat(repeat(Cube.solved(), "R U R' U'", 6).isSolved()).isTrue();
        assertThat(repeat(Cube.solved(), "R U R' U'", 5).isSolved()).isFalse();
    }

    @Test void aKnownScrambleProducesTheExpectedFaceletString() {
        // Reference 1: derived from the face layout by hand. R moves F's right column up to U, U's to B, B's to D, D's to F.
        String afterR = "UUFUUFUUFRRRRRRRRRFFDFFDFFDDDBDDBDDBLLLLLLLLLUBBUBBUBB";
        assertThat(Cube.solved().apply("R").toFaceletString()).isEqualTo(afterR);

        // Reference 2: U moves the top rows of F, L, B, R around (F -> L -> B -> R -> F), the top face stays.
        String afterU = "UUUUUUUUU" + "BBBRRRRRR" + "RRRFFFFFF" + "DDDDDDDDD" + "FFFLLLLLL" + "LLLBBBBBB";
        assertThat(Cube.solved().apply("U").toFaceletString()).isEqualTo(afterU);

        // Reference 3: Kociemba's published position, in both directions.
        assertThat(Cube.solved().apply(inverseOf(KOCIEMBA_SOLUTION)).toFaceletString()).isEqualTo(KOCIEMBA_POSITION);
        assertThat(Cube.fromFaceletString(KOCIEMBA_POSITION).apply(KOCIEMBA_SOLUTION).isSolved()).isTrue();
    }

    @Test void invalidMoveTextThrowsAClearException() {
        for (String badMove : new String[]{"X", "R3", "r", "R2'", "R'2", "RU", "R,U", "M", "Rw", "'"}) {
            assertThatThrownBy(() -> Cube.solved().apply("R " + badMove))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Invalid move '" + badMove + "'")
                    .hasMessageContaining("Valid moves: U U' U2 R R' R2 F F' F2 D D' D2 L L' L2 B B' B2");
        }
    }

    // ---- Extra behaviour ----

    @Test void aMoveDoesNotChangeTheCubeItWasAppliedTo() {
        Cube original = Cube.solved();
        original.apply("R U F");
        assertThat(original.isSolved()).isTrue();
    }

    @Test void blankAlgorithmMeansNoMovesAndExtraSpacesAreFine() {
        assertThat(Cube.solved().apply("").isSolved()).isTrue();
        assertThat(Cube.solved().apply("   ").isSolved()).isTrue();
        assertThat(Cube.solved().apply("  R   U ")).isEqualTo(Cube.solved().apply("R U"));
    }

    @Test void nullAlgorithmThrows() {
        assertThatThrownBy(() -> Cube.solved().apply((String) null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void centersNeverMove() {
        String facelets = Cube.solved().apply("R U F D L B R' U2 F2 L2").toFaceletString();
        assertThat("" + facelets.charAt(4) + facelets.charAt(13) + facelets.charAt(22)
                + facelets.charAt(31) + facelets.charAt(40) + facelets.charAt(49)).isEqualTo("URFDLB");
    }

    @Test void wellKnownMoveSequencesHaveTheirKnownOrders() {
        assertThat(repeat(Cube.solved(), "R U", 105).isSolved()).isTrue();
        assertThat(repeat(Cube.solved(), "R U'", 63).isSolved()).isTrue();
    }

    @Test void randomAlgorithmsKeepNineStickersPerColourAndAreUndoneByTheirInverse() {
        Random random = new Random(42); // fixed seed: the test is repeatable
        Move[] moves = Move.values();
        for (int run = 0; run < 500; run++) {
            StringBuilder algorithm = new StringBuilder();
            int length = 1 + random.nextInt(40);
            for (int i = 0; i < length; i++) {
                algorithm.append(moves[random.nextInt(moves.length)].notation()).append(' ');
            }
            String text = algorithm.toString().trim();
            Cube cube = Cube.solved().apply(text);
            assertThat(Cube.fromFaceletString(cube.toFaceletString())).isEqualTo(cube); // valid colour counts
            assertThat(cube.apply(inverseOf(text)).isSolved()).isTrue();
        }
    }

    // ---- Facelet string validation ----

    @Test void faceletStringOfTheWrongLengthIsRejected() {
        assertThatThrownBy(() -> Cube.fromFaceletString("UUU")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("54");
        assertThatThrownBy(() -> Cube.fromFaceletString(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Cube.fromFaceletString(Cube.SOLVED + "U")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void faceletStringWithAnUnknownLetterIsRejected() {
        String bad = "X" + Cube.SOLVED.substring(1);
        assertThatThrownBy(() -> Cube.fromFaceletString(bad)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid facelet 'X'");
    }

    @Test void faceletStringWithTheWrongColourCountsIsRejected() {
        String bad = "R" + Cube.SOLVED.substring(1); // ten R, eight U
        assertThatThrownBy(() -> Cube.fromFaceletString(bad)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("9 times");
    }
}
