package com.iacademy.cstimer.scramble;

import com.iacademy.cstimer.cube.Move;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Random-move 3x3 scramble generator, like csTimer's "random move" mode. Plain Java, no Spring.
 *
 * <p>Rules:
 * <ul>
 *   <li>The default length is 20 moves; a length from 15 to 30 can be requested.</li>
 *   <li>The same face is never used twice in a row (no {@code R R2}).</li>
 *   <li>Three moves on one axis never go face, opposite face, same face again (no {@code R L R}).
 *       The axes are U/D, R/L and F/B.</li>
 * </ul>
 *
 * <p>Pass a seed or a {@link Random} to the constructor to get deterministic scrambles in tests. Every call to
 * {@code generate} advances the same random stream, so two generators built with the same seed produce the same
 * sequence of scrambles.
 */
public final class ScrambleGenerator {

    public static final int DEFAULT_LENGTH = 20;
    public static final int MIN_LENGTH = 15;
    public static final int MAX_LENGTH = 30;

    private static final char[] FACES = {'U', 'R', 'F', 'D', 'L', 'B'};
    private static final String[] SUFFIXES = {"", "2", "'"}; // clockwise, half turn, counterclockwise

    private final Random random;

    /** Creates a generator with a random seed. */
    public ScrambleGenerator() {
        this(new Random());
    }

    /** Creates a deterministic generator from a seed. */
    public ScrambleGenerator(long seed) {
        this(new Random(seed));
    }

    public ScrambleGenerator(Random random) {
        if (random == null) {
            throw new IllegalArgumentException("random must not be null");
        }
        this.random = random;
    }

    /** Generates a scramble of {@value #DEFAULT_LENGTH} moves. */
    public String generate() {
        return generate(DEFAULT_LENGTH);
    }

    /**
     * Generates a scramble as space-separated notation, for example {@code R U2 F' D L2 B}.
     *
     * @throws IllegalArgumentException if the length is not between 15 and 30
     */
    public String generate(int length) {
        return generateMoves(length).stream().map(Move::notation).collect(Collectors.joining(" "));
    }

    /**
     * Generates a scramble as a list of moves.
     *
     * @throws IllegalArgumentException if the length is not between 15 and 30
     */
    public List<Move> generateMoves(int length) {
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            throw new IllegalArgumentException("Scramble length must be between " + MIN_LENGTH + " and "
                    + MAX_LENGTH + " but was " + length);
        }
        List<Move> moves = new ArrayList<>(length);
        char last = 0;       // 0 means "no move yet"
        char beforeLast = 0;
        for (int i = 0; i < length; i++) {
            char face = pickFace(last, beforeLast);
            moves.add(Move.parse(face + SUFFIXES[random.nextInt(SUFFIXES.length)]));
            beforeLast = last;
            last = face;
        }
        return moves;
    }

    private char pickFace(char last, char beforeLast) {
        List<Character> allowed = new ArrayList<>(FACES.length);
        for (char candidate : FACES) {
            if (candidate == last) {
                continue; // never the same face twice in a row
            }
            if (last != 0 && beforeLast != 0 && axis(last) == axis(beforeLast) && candidate == beforeLast) {
                continue; // never face, opposite face, same face again (no R L R)
            }
            allowed.add(candidate);
        }
        return allowed.get(random.nextInt(allowed.size()));
    }

    /** U/D is axis 0, R/L is axis 1 and F/B is axis 2. */
    private static int axis(char face) {
        return switch (face) {
            case 'U', 'D' -> 0;
            case 'R', 'L' -> 1;
            default -> 2; // F, B
        };
    }
}
