package com.iacademy.cstimer.scramble.twophase;

import java.util.Random;

/**
 * The cube at cubie level (HOM-44): which corner and edge sits in each position and how it is twisted or flipped.
 * This is the model Kociemba's two-phase algorithm works on; {@link com.iacademy.cstimer.cube.Cube} is the
 * sticker model used everywhere else. {@link #toFaceletString()} converts between the two, and the tests check every
 * random-state scramble against the sticker model.
 *
 * <p>Corners: URF UFL ULB UBR DFR DLF DBL DRB. Edges: UR UF UL UB DR DF DL DB FR FL BL BR. Faces and moves are in the
 * order U R F D L B; move index = 3 * face + (0 for a quarter turn clockwise, 1 for a half turn, 2 counterclockwise).
 */
final class CubieCube {
    final int[] cp = new int[8];
    final int[] co = new int[8];
    final int[] ep = new int[12];
    final int[] eo = new int[12];

    // The six clockwise quarter turns, as in Kociemba's definition of the cubie level.
    private static final int[][] MOVE_CP = {
            {3, 0, 1, 2, 4, 5, 6, 7}, {4, 1, 2, 0, 7, 5, 6, 3}, {1, 5, 2, 3, 0, 4, 6, 7},
            {0, 1, 2, 3, 5, 6, 7, 4}, {0, 2, 6, 3, 4, 1, 5, 7}, {0, 1, 3, 7, 4, 5, 2, 6}};
    private static final int[][] MOVE_CO = {
            {0, 0, 0, 0, 0, 0, 0, 0}, {2, 0, 0, 1, 1, 0, 0, 2}, {1, 2, 0, 0, 2, 1, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0}, {0, 1, 2, 0, 0, 2, 1, 0}, {0, 0, 1, 2, 0, 0, 2, 1}};
    private static final int[][] MOVE_EP = {
            {3, 0, 1, 2, 4, 5, 6, 7, 8, 9, 10, 11}, {8, 1, 2, 3, 11, 5, 6, 7, 4, 9, 10, 0},
            {0, 9, 2, 3, 4, 8, 6, 7, 1, 5, 10, 11}, {0, 1, 2, 3, 5, 6, 7, 4, 8, 9, 10, 11},
            {0, 1, 10, 3, 4, 5, 9, 7, 8, 2, 6, 11}, {0, 1, 2, 11, 4, 5, 6, 10, 8, 9, 3, 7}};
    private static final int[][] MOVE_EO = {
            {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
            {0, 1, 0, 0, 0, 1, 0, 0, 1, 1, 0, 0}, {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 1, 1}};

    /** The 18 moves as cubie cubes, index 3 * face + power. */
    static final CubieCube[] MOVES = new CubieCube[18];

    static {
        for (int face = 0; face < 6; face++) {
            CubieCube quarter = new CubieCube();
            System.arraycopy(MOVE_CP[face], 0, quarter.cp, 0, 8);
            System.arraycopy(MOVE_CO[face], 0, quarter.co, 0, 8);
            System.arraycopy(MOVE_EP[face], 0, quarter.ep, 0, 12);
            System.arraycopy(MOVE_EO[face], 0, quarter.eo, 0, 12);
            CubieCube power = new CubieCube();
            for (int p = 0; p < 3; p++) {
                power = power.multiply(quarter);
                MOVES[3 * face + p] = power;
            }
        }
    }

    /** The solved cube. */
    CubieCube() {
        for (int i = 0; i < 8; i++) cp[i] = i;
        for (int i = 0; i < 12; i++) ep[i] = i;
    }

    CubieCube copy() {
        CubieCube c = new CubieCube();
        System.arraycopy(cp, 0, c.cp, 0, 8);
        System.arraycopy(co, 0, c.co, 0, 8);
        System.arraycopy(ep, 0, c.ep, 0, 12);
        System.arraycopy(eo, 0, c.eo, 0, 12);
        return c;
    }

    /** This cube followed by {@code b} (for example a move). */
    CubieCube multiply(CubieCube b) {
        CubieCube r = new CubieCube();
        for (int i = 0; i < 8; i++) {
            r.cp[i] = cp[b.cp[i]];
            r.co[i] = (co[b.cp[i]] + b.co[i]) % 3;
        }
        for (int i = 0; i < 12; i++) {
            r.ep[i] = ep[b.ep[i]];
            r.eo[i] = (eo[b.ep[i]] + b.eo[i]) % 2;
        }
        return r;
    }

    CubieCube move(int m) {
        return multiply(MOVES[m]);
    }

    // ---- coordinates ----

    /** Corner orientation, 0..2186. */
    int twist() {
        int t = 0;
        for (int i = 0; i < 7; i++) t = 3 * t + co[i];
        return t;
    }

    void setTwist(int twist) {
        int sum = 0;
        for (int i = 6; i >= 0; i--) {
            co[i] = twist % 3;
            sum += co[i];
            twist /= 3;
        }
        co[7] = (3 - sum % 3) % 3;
    }

    /** Edge orientation, 0..2047. */
    int flip() {
        int f = 0;
        for (int i = 0; i < 11; i++) f = 2 * f + eo[i];
        return f;
    }

    void setFlip(int flip) {
        int sum = 0;
        for (int i = 10; i >= 0; i--) {
            eo[i] = flip % 2;
            sum += eo[i];
            flip /= 2;
        }
        eo[11] = sum % 2;
    }

    /** Which 4 of the 12 positions hold the middle-layer edges FR FL BL BR (order ignored), 0..494; solved is 0. */
    int slice() {
        int a = 0;
        int x = 0;
        for (int j = 11; j >= 0; j--) {
            if (ep[j] >= 8) {
                a += binomial(11 - j, x + 1);
                x++;
            }
        }
        return a;
    }

    /** Puts the middle-layer edges in the positions given by a slice coordinate, all other edges anywhere. */
    void setSlice(int slice) {
        int[] sliceEdges = {8, 9, 10, 11};
        int[] otherEdges = {0, 1, 2, 3, 4, 5, 6, 7};
        java.util.Arrays.fill(ep, -1);
        int x = 4;
        for (int j = 0; j < 12; j++) {
            int value = binomial(11 - j, x);
            if (x > 0 && slice >= value) {
                slice -= value;
                ep[j] = sliceEdges[4 - x];
                x--;
            }
        }
        int other = 0;
        for (int j = 0; j < 12; j++) if (ep[j] == -1) ep[j] = otherEdges[other++];
    }

    /** Corner permutation, 0..40319. */
    int cornerPerm() {
        return rank(cp, 0, 8, 0);
    }

    void setCornerPerm(int index) {
        unrank(index, cp, 0, 8, 0);
    }

    /** Permutation of the 8 U and D layer edges (phase 2 only, when they are in positions 0..7), 0..40319. */
    int udEdgePerm() {
        return rank(ep, 0, 8, 0);
    }

    void setUdEdgePerm(int index) {
        unrank(index, ep, 0, 8, 0);
        for (int i = 8; i < 12; i++) ep[i] = i;
    }

    /** Permutation of the 4 middle-layer edges among themselves (phase 2 only), 0..23. */
    int slicePerm() {
        return rank(ep, 8, 4, 8);
    }

    void setSlicePerm(int index) {
        for (int i = 0; i < 8; i++) ep[i] = i;
        unrank(index, ep, 8, 4, 8);
    }

    /** Lehmer-code rank of the values {@code base..base+n-1} stored in {@code a[from..from+n-1]}. */
    private static int rank(int[] a, int from, int n, int base) {
        int r = 0;
        for (int i = 0; i < n; i++) {
            int smaller = 0;
            for (int j = i + 1; j < n; j++) if (a[from + j] < a[from + i]) smaller++;
            r = r * (n - i) + smaller;
        }
        return r;
    }

    private static void unrank(int r, int[] a, int from, int n, int base) {
        int[] digits = new int[n];
        for (int i = n - 1; i >= 0; i--) {
            digits[i] = r % (n - i);
            r /= (n - i);
        }
        java.util.List<Integer> left = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) left.add(base + i);
        for (int i = 0; i < n; i++) a[from + i] = left.remove(digits[i]);
    }

    static int binomial(int n, int k) {
        if (k < 0 || k > n) return 0;
        int r = 1;
        for (int i = 0; i < k; i++) r = r * (n - i) / (i + 1);
        return r;
    }

    // ---- random state and stickers ----

    /** A uniformly random solvable cube: every reachable position is equally likely. */
    static CubieCube random(Random random) {
        CubieCube c = new CubieCube();
        c.setTwist(random.nextInt(2187));
        c.setFlip(random.nextInt(2048));
        shuffle(c.cp, random);
        shuffle(c.ep, random);
        if (parity(c.cp) != parity(c.ep)) { // corner and edge permutation parity must match
            int t = c.ep[0];
            c.ep[0] = c.ep[1];
            c.ep[1] = t;
        }
        return c;
    }

    private static void shuffle(int[] a, Random random) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    static int parity(int[] a) {
        int p = 0;
        for (int i = 0; i < a.length; i++) for (int j = i + 1; j < a.length; j++) if (a[i] > a[j]) p ^= 1;
        return p;
    }

    // Sticker positions (0..53, faces U R F D L B with 9 stickers each) of each corner and edge position.
    private static final int[][] CORNER_FACELET = {
            {8, 9, 20}, {6, 18, 38}, {0, 36, 47}, {2, 45, 11}, {29, 26, 15}, {27, 44, 24}, {33, 53, 42}, {35, 17, 51}};
    private static final int[][] EDGE_FACELET = {
            {5, 10}, {7, 19}, {3, 37}, {1, 46}, {32, 16}, {28, 25}, {30, 43}, {34, 52},
            {23, 12}, {21, 41}, {50, 39}, {48, 14}};
    private static final char[][] CORNER_COLOR = {
            {'U', 'R', 'F'}, {'U', 'F', 'L'}, {'U', 'L', 'B'}, {'U', 'B', 'R'},
            {'D', 'F', 'R'}, {'D', 'L', 'F'}, {'D', 'B', 'L'}, {'D', 'R', 'B'}};
    private static final char[][] EDGE_COLOR = {
            {'U', 'R'}, {'U', 'F'}, {'U', 'L'}, {'U', 'B'}, {'D', 'R'}, {'D', 'F'}, {'D', 'L'}, {'D', 'B'},
            {'F', 'R'}, {'F', 'L'}, {'B', 'L'}, {'B', 'R'}};

    /** The 54-character sticker string in the same convention as {@code Cube.toFaceletString()}. */
    String toFaceletString() {
        char[] f = new char[54];
        for (int face = 0; face < 6; face++) f[9 * face + 4] = "URFDLB".charAt(face);
        for (int i = 0; i < 8; i++) {
            for (int n = 0; n < 3; n++) f[CORNER_FACELET[i][(n + co[i]) % 3]] = CORNER_COLOR[cp[i]][n];
        }
        for (int i = 0; i < 12; i++) {
            for (int n = 0; n < 2; n++) f[EDGE_FACELET[i][(n + eo[i]) % 2]] = EDGE_COLOR[ep[i]][n];
        }
        return new String(f);
    }
}
