package com.iacademy.cstimer.scramble;

import com.iacademy.cstimer.cube.Cube;
import com.iacademy.cstimer.cube.Move;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

// HOM-19: the random-move scramble generator. Plain Java, no Spring context, so these run in milliseconds.
class ScrambleGeneratorTests {

    private static final Pattern FORMAT = Pattern.compile("^[URFDLB][2']?( [URFDLB][2']?)*$");

    private static int axis(char face) {
        return switch (face) {
            case 'U', 'D' -> 0;
            case 'R', 'L' -> 1;
            default -> 2; // F, B
        };
    }

    /** Checks both rules from the ticket on the raw text, independent of the generator's own logic. */
    private static void assertFollowsRules(String scramble) {
        String[] tokens = scramble.split(" ");
        for (int i = 1; i < tokens.length; i++) {
            char face = tokens[i].charAt(0);
            char previous = tokens[i - 1].charAt(0);
            assertThat(face).as("same face twice in a row in: " + scramble).isNotEqualTo(previous);
            if (i >= 2) {
                char beforePrevious = tokens[i - 2].charAt(0);
                boolean faceOppositeFace = axis(face) == axis(previous) && axis(previous) == axis(beforePrevious)
                        && face == beforePrevious;
                assertThat(faceOppositeFace).as("face, opposite face, same face again in: " + scramble).isFalse();
            }
        }
    }

    // ---- Length ----

    @Test void defaultLengthIsTwentyMoves() {
        assertThat(ScrambleGenerator.DEFAULT_LENGTH).isEqualTo(20);
        assertThat(new ScrambleGenerator(1).generate().split(" ")).hasSize(20);
    }

    @Test void everyScrambleHasExactlyTheRequestedLength() {
        ScrambleGenerator generator = new ScrambleGenerator(99);
        for (int length = 15; length <= 30; length++) {
            for (int i = 0; i < 200; i++) {
                assertThat(generator.generate(length).split(" ")).hasSize(length);
                assertThat(generator.generateMoves(length)).hasSize(length);
            }
        }
    }

    @Test void boundaryLengthsAreAccepted() {
        ScrambleGenerator generator = new ScrambleGenerator(1);
        assertThat(generator.generate(15).split(" ")).hasSize(15);
        assertThat(generator.generate(30).split(" ")).hasSize(30);
    }

    @Test void lengthOutsideFifteenToThirtyIsRejected() {
        ScrambleGenerator generator = new ScrambleGenerator(1);
        for (int length : new int[] {Integer.MIN_VALUE, -1, 0, 1, 14, 31, 100, Integer.MAX_VALUE}) {
            assertThatThrownBy(() -> generator.generate(length)).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("15").hasMessageContaining("30");
            assertThatThrownBy(() -> generator.generateMoves(length)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    // ---- Rules ----

    @Test void tenThousandDefaultScramblesAllFollowBothRules() {
        ScrambleGenerator generator = new ScrambleGenerator(2024);
        for (int i = 0; i < 10_000; i++) {
            assertFollowsRules(generator.generate());
        }
    }

    @Test void tenThousandScramblesOfEveryLengthFollowBothRules() {
        ScrambleGenerator generator = new ScrambleGenerator(7);
        for (int i = 0; i < 10_000; i++) {
            int length = ScrambleGenerator.MIN_LENGTH + (i % (ScrambleGenerator.MAX_LENGTH - ScrambleGenerator.MIN_LENGTH + 1));
            assertFollowsRules(generator.generate(length));
        }
    }

    @Test void theRuleCheckerItselfCatchesBadScrambles() {
        assertThatThrownBy(() -> assertFollowsRules("R R2 U")).isInstanceOf(AssertionError.class);
        assertThatThrownBy(() -> assertFollowsRules("R L R")).isInstanceOf(AssertionError.class);
        assertThatThrownBy(() -> assertFollowsRules("U D' U2")).isInstanceOf(AssertionError.class);
        assertFollowsRules("R L U R L"); // opposite faces are fine as long as the pattern is not face-opposite-face
    }

    // ---- Seeds ----

    @Test void sameSeedAlwaysYieldsTheSameScramble() {
        for (long seed : new long[] {0, 1, 42, -5, Long.MAX_VALUE}) {
            assertThat(new ScrambleGenerator(seed).generate()).isEqualTo(new ScrambleGenerator(seed).generate());
            assertThat(new ScrambleGenerator(seed).generate(25)).isEqualTo(new ScrambleGenerator(seed).generate(25));
        }
    }

    @Test void sameSeedYieldsTheSameSequenceOfScrambles() {
        ScrambleGenerator fromSeed = new ScrambleGenerator(123);
        ScrambleGenerator fromRandom = new ScrambleGenerator(new Random(123));
        for (int i = 0; i < 100; i++) {
            assertThat(fromSeed.generate()).isEqualTo(fromRandom.generate());
        }
    }

    @Test void differentSeedsGiveDifferentScrambles() {
        assertThat(new ScrambleGenerator(1).generate()).isNotEqualTo(new ScrambleGenerator(2).generate());
    }

    @Test void consecutiveScramblesFromOneGeneratorDiffer() {
        ScrambleGenerator generator = new ScrambleGenerator(5);
        assertThat(generator.generate()).isNotEqualTo(generator.generate());
    }

    @Test void nullRandomIsRejected() {
        assertThatThrownBy(() -> new ScrambleGenerator((Random) null)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---- Output and the cube model ----

    @Test void outputIsSpaceSeparatedNotation() {
        ScrambleGenerator generator = new ScrambleGenerator(11);
        for (int i = 0; i < 1_000; i++) {
            String scramble = generator.generate();
            assertThat(FORMAT.matcher(scramble).matches()).as(scramble).isTrue();
        }
    }

    @Test void everyScrambleCanBeAppliedByCubeApplyWithoutErrors() {
        ScrambleGenerator generator = new ScrambleGenerator(31337);
        for (int i = 0; i < 2_000; i++) {
            String scramble = generator.generate(15 + (i % 16));
            assertThatCode(() -> Cube.solved().apply(scramble)).as(scramble).doesNotThrowAnyException();
        }
    }

    @Test void aScrambleActuallyChangesTheCube() {
        ScrambleGenerator generator = new ScrambleGenerator(77);
        for (int i = 0; i < 1_000; i++) {
            assertThat(Cube.solved().apply(generator.generate()).isSolved()).isFalse();
        }
    }

    @Test void moveListAndTextDescribeTheSameScramble() {
        String text = new ScrambleGenerator(8).generate(22);
        List<Move> moves = new ScrambleGenerator(8).generateMoves(22);
        Cube fromList = Cube.solved();
        for (Move move : moves) {
            fromList = fromList.apply(move);
        }
        assertThat(fromList).isEqualTo(Cube.solved().apply(text));
        assertThat(moves.stream().map(Move::notation).toList()).containsExactly(text.split(" "));
    }

    // ---- Distribution ----

    @Test void allEighteenMovesAppearOverManyScrambles() {
        ScrambleGenerator generator = new ScrambleGenerator(2);
        Set<Move> seen = EnumSet.noneOf(Move.class);
        for (int i = 0; i < 500; i++) {
            seen.addAll(generator.generateMoves(20));
        }
        assertThat(seen).isEqualTo(EnumSet.allOf(Move.class));
    }

    @Test void facesAndTurnTypesAreRoughlyEvenlyDistributed() {
        ScrambleGenerator generator = new ScrambleGenerator(4242);
        Map<Character, Integer> faces = new HashMap<>();
        Map<Integer, Integer> turns = new HashMap<>();
        int total = 0;
        for (int i = 0; i < 10_000; i++) {
            for (Move move : generator.generateMoves(20)) {
                faces.merge(move.face(), 1, Integer::sum);
                turns.merge(move.quarterTurns(), 1, Integer::sum);
                total++;
            }
        }
        assertThat(faces).hasSize(6);
        assertThat(turns).hasSize(3);
        double expectedFace = total / 6.0;
        for (int count : faces.values()) {
            assertThat(Math.abs(count - expectedFace)).isLessThan(expectedFace * 0.05);
        }
        double expectedTurn = total / 3.0;
        for (int count : turns.values()) {
            assertThat(Math.abs(count - expectedTurn)).isLessThan(expectedTurn * 0.02);
        }
    }
}
