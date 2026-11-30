package com.iacademy.cstimer.cube;

/**
 * A 3x3 cube as 54 facelets (stickers). Immutable: every move returns a new Cube. Plain Java, no Spring.
 *
 * <p>The facelet string lists the faces U, R, F, D, L, B, nine stickers each, read row by row as in the unfolded net.
 * A solved cube is {@link #SOLVED}.
 */
public final class Cube {
    public static final String SOLVED = "UUUUUUUUURRRRRRRRRFFFFFFFFFDDDDDDDDDLLLLLLLLLBBBBBBBBB";

    private static final String COLORS = "URFDLB";

    private final String facelets;

    private Cube(String facelets) {
        this.facelets = facelets;
    }

    public static Cube solved() {
        return new Cube(SOLVED);
    }

    /**
     * Creates a cube from a 54-character facelet string.
     *
     * @throws IllegalArgumentException if the length is not 54 or a letter other than U R F D L B appears,
     *                                  or a letter does not appear exactly 9 times
     */
    public static Cube fromFaceletString(String faceletString) {
        if (faceletString == null || faceletString.length() != 54) {
            throw new IllegalArgumentException("A facelet string needs exactly 54 characters");
        }
        int[] counts = new int[6];
        for (char c : faceletString.toCharArray()) {
            int color = COLORS.indexOf(c);
            if (color < 0) {
                throw new IllegalArgumentException("Invalid facelet '" + c + "'. Use only U R F D L B");
            }
            counts[color]++;
        }
        for (int color = 0; color < 6; color++) {
            if (counts[color] != 9) {
                throw new IllegalArgumentException("Each of U R F D L B must appear 9 times, but "
                        + COLORS.charAt(color) + " appears " + counts[color] + " times");
            }
        }
        return new Cube(faceletString);
    }

    /** Returns the cube after one move. This cube is not changed. */
    public Cube apply(Move move) {
        int[] source = MoveTables.permutation(move);
        char[] result = new char[54];
        for (int target = 0; target < 54; target++) {
            result[target] = facelets.charAt(source[target]);
        }
        return new Cube(new String(result));
    }

    /**
     * Returns the cube after a space-separated algorithm such as "R U R' U'". Blank text means no moves.
     *
     * @throws IllegalArgumentException naming the first invalid move
     */
    public Cube apply(String algorithm) {
        if (algorithm == null) {
            throw new IllegalArgumentException("Algorithm must not be null");
        }
        String trimmed = algorithm.trim();
        if (trimmed.isEmpty()) {
            return this;
        }
        Cube cube = this;
        for (String token : trimmed.split("\\s+")) {
            cube = cube.apply(Move.parse(token));
        }
        return cube;
    }

    public String toFaceletString() {
        return facelets;
    }

    public boolean isSolved() {
        return facelets.equals(SOLVED);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Cube cube && cube.facelets.equals(facelets);
    }

    @Override
    public int hashCode() {
        return facelets.hashCode();
    }

    @Override
    public String toString() {
        return facelets;
    }
}
