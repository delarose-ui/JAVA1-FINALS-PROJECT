package com.iacademy.cstimer.scramble.twophase;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Kociemba's two-phase algorithm (HOM-44), written for this project (no third-party solver, so no license
 * question). Plain Java, no Spring.
 *
 * <p>Phase 1 brings the cube into the subgroup G1 = &lt;U, D, R2, L2, F2, B2&gt; (all corners and edges oriented,
 * middle-layer edges in the middle layer), phase 2 solves it inside G1. Both phases are IDA* searches with pruning
 * tables. The tables are built once in the constructor (about one second, roughly 6 MB); after that a solve takes
 * a few milliseconds.
 *
 * <p>Used for random-state scrambles: pick a uniformly random cube, solve it, and the scramble is the inverse of the
 * solution. Thread-safe after construction: the tables are read-only and every solve has its own search state.
 */
public final class TwoPhaseSolver {
    static final int N_TWIST = 2187;
    static final int N_FLIP = 2048;
    static final int N_SLICE = 495;
    static final int N_PERM8 = 40320;
    static final int N_SLICE_PERM = 24;

    /** The 10 moves of phase 2: U U2 U' R2 F2 D D2 D' L2 B2. */
    static final int[] PHASE2_MOVES = {0, 1, 2, 4, 7, 9, 10, 11, 13, 16};
    private static final String[] MOVE_NAMES = {
            "U", "U2", "U'", "R", "R2", "R'", "F", "F2", "F'", "D", "D2", "D'", "L", "L2", "L'", "B", "B2", "B'"};

    // Move tables: coordinate after a move. Phase 2 tables are only filled for phase 2 moves.
    private final short[][] twistMove = new short[N_TWIST][18];
    private final short[][] flipMove = new short[N_FLIP][18];
    private final short[][] sliceMove = new short[N_SLICE][18];
    private final char[][] cornerPermMove = new char[N_PERM8][18];
    private final char[][] udEdgePermMove = new char[N_PERM8][18];
    private final byte[][] slicePermMove = new byte[N_SLICE_PERM][18];

    // Pruning tables: a lower bound for the number of moves still needed.
    private final byte[] sliceTwistPrune = new byte[N_SLICE * N_TWIST];
    private final byte[] sliceFlipPrune = new byte[N_SLICE * N_FLIP];
    private final byte[] slicePermCornerPrune = new byte[N_SLICE_PERM * N_PERM8];
    private final byte[] slicePermEdgePrune = new byte[N_SLICE_PERM * N_PERM8];

    public TwoPhaseSolver() {
        buildMoveTables();
        buildPrune(sliceTwistPrune, N_TWIST, all18(), (slice, other, m) -> sliceMove[slice][m] * N_TWIST + twistMove[other][m]);
        buildPrune(sliceFlipPrune, N_FLIP, all18(), (slice, other, m) -> sliceMove[slice][m] * N_FLIP + flipMove[other][m]);
        buildPrune(slicePermCornerPrune, N_PERM8, PHASE2_MOVES,
                (sp, other, m) -> slicePermMove[sp][m] * N_PERM8 + cornerPermMove[other][m]);
        buildPrune(slicePermEdgePrune, N_PERM8, PHASE2_MOVES,
                (sp, other, m) -> slicePermMove[sp][m] * N_PERM8 + udEdgePermMove[other][m]);
    }

    private static int[] all18() {
        int[] moves = new int[18];
        for (int i = 0; i < 18; i++) moves[i] = i;
        return moves;
    }

    private void buildMoveTables() {
        for (int i = 0; i < N_TWIST; i++) {
            CubieCube c = new CubieCube();
            c.setTwist(i);
            for (int m = 0; m < 18; m++) twistMove[i][m] = (short) c.move(m).twist();
        }
        for (int i = 0; i < N_FLIP; i++) {
            CubieCube c = new CubieCube();
            c.setFlip(i);
            for (int m = 0; m < 18; m++) flipMove[i][m] = (short) c.move(m).flip();
        }
        for (int i = 0; i < N_SLICE; i++) {
            CubieCube c = new CubieCube();
            c.setSlice(i);
            for (int m = 0; m < 18; m++) sliceMove[i][m] = (short) c.move(m).slice();
        }
        for (int i = 0; i < N_PERM8; i++) {
            CubieCube corners = new CubieCube();
            corners.setCornerPerm(i);
            CubieCube edges = new CubieCube();
            edges.setUdEdgePerm(i);
            for (int m = 0; m < 18; m++) cornerPermMove[i][m] = (char) corners.move(m).cornerPerm();
            for (int m : PHASE2_MOVES) udEdgePermMove[i][m] = (char) edges.move(m).udEdgePerm();
        }
        for (int i = 0; i < N_SLICE_PERM; i++) {
            CubieCube c = new CubieCube();
            c.setSlicePerm(i);
            for (int m : PHASE2_MOVES) slicePermMove[i][m] = (byte) c.move(m).slicePerm();
        }
    }

    private interface Step {
        int apply(int first, int second, int move);
    }

    /** Breadth-first search from the solved state (index 0) over a table indexed first * secondSize + second. */
    private static void buildPrune(byte[] table, int secondSize, int[] moves, Step step) {
        java.util.Arrays.fill(table, (byte) -1);
        table[0] = 0;
        int filled = 1;
        for (byte depth = 0; filled < table.length; depth++) {
            int before = filled;
            for (int i = 0; i < table.length; i++) {
                if (table[i] != depth) continue;
                int first = i / secondSize;
                int second = i % secondSize;
                for (int m : moves) {
                    int next = step.apply(first, second, m);
                    if (table[next] == -1) {
                        table[next] = (byte) (depth + 1);
                        filled++;
                    }
                }
            }
            if (filled == before) break; // the rest is unreachable (cannot happen for these coordinates)
        }
    }

    // ---- solving ----

    /**
     * Solves the cube in at most {@code maxLength} moves, or returns null if no such solution was found before
     * {@code deadlineNanos} ({@link System#nanoTime()}).
     */
    List<Integer> solve(CubieCube cube, int maxLength, long deadlineNanos) {
        Search search = new Search(cube, maxLength, deadlineNanos);
        int twist = cube.twist();
        int flip = cube.flip();
        int slice = cube.slice();
        for (int depth1 = 0; depth1 <= maxLength; depth1++) {
            if (search.phase1(twist, flip, slice, 0, depth1, -1)) return search.result;
            if (search.timedOut) return null;
        }
        return null;
    }

    /** The scramble that produces {@code cube} from a solved cube: the inverse of a solution. */
    String scrambleFor(CubieCube cube, int maxLength, long deadlineNanos) {
        List<Integer> solution = solve(cube, maxLength, deadlineNanos);
        if (solution == null) return null;
        StringBuilder text = new StringBuilder();
        for (int i = solution.size() - 1; i >= 0; i--) {
            int m = solution.get(i);
            int inverse = 3 * (m / 3) + (2 - m % 3); // U <-> U', U2 stays
            if (!text.isEmpty()) text.append(' ');
            text.append(MOVE_NAMES[inverse]);
        }
        return text.toString();
    }

    /** A random-state scramble of at most {@code maxLength} moves, or null if the deadline passed first. */
    public String randomStateScramble(Random random, int maxLength, long deadlineNanos) {
        CubieCube cube = CubieCube.random(random);
        return scrambleFor(cube, maxLength, deadlineNanos);
    }

    /** Two faces may follow each other unless they are the same face, or opposite faces in the "wrong" order. */
    private static boolean allowedAfter(int face, int lastFace) {
        if (lastFace < 0) return true;
        return face != lastFace && !(face % 3 == lastFace % 3 && face < lastFace);
    }

    private static boolean isPhase2Move(int m) {
        int face = m / 3;
        return face == 0 || face == 3 || m % 3 == 1;
    }

    private final class Search {
        final CubieCube start;
        final int maxLength;
        final long deadline;
        final int[] moves = new int[32];
        List<Integer> result;
        boolean timedOut;
        int calls;

        Search(CubieCube start, int maxLength, long deadline) {
            this.start = start;
            this.maxLength = maxLength;
            this.deadline = deadline;
        }

        boolean phase1(int twist, int flip, int slice, int depth, int togo, int lastFace) {
            if ((++calls & 1023) == 0 && System.nanoTime() > deadline) {
                timedOut = true;
                return false;
            }
            if (togo == 0) {
                if (twist != 0 || flip != 0 || slice != 0) return false;
                // A phase 1 solution that ends with a phase 2 move was already tried one move shorter.
                if (depth > 0 && isPhase2Move(moves[depth - 1])) return false;
                return startPhase2(depth);
            }
            for (int m = 0; m < 18; m++) {
                int face = m / 3;
                if (!allowedAfter(face, lastFace)) continue;
                int nt = twistMove[twist][m];
                int nf = flipMove[flip][m];
                int ns = sliceMove[slice][m];
                int bound = Math.max(sliceTwistPrune[ns * N_TWIST + nt], sliceFlipPrune[ns * N_FLIP + nf]);
                if (bound > togo - 1) continue;
                // Reaching G1 early only makes sense at the last step.
                if (bound == 0 && togo - 1 > 0 && togo - 1 < 5) continue;
                moves[depth] = m;
                if (phase1(nt, nf, ns, depth + 1, togo - 1, face)) return true;
                if (timedOut) return false;
            }
            return false;
        }

        boolean startPhase2(int depth1) {
            CubieCube c = start.copy();
            for (int i = 0; i < depth1; i++) c = c.move(moves[i]);
            int cp = c.cornerPerm();
            int ep = c.udEdgePerm();
            int sp = c.slicePerm();
            int lastFace = depth1 == 0 ? -1 : moves[depth1 - 1] / 3;
            int bound = Math.max(slicePermCornerPrune[sp * N_PERM8 + cp], slicePermEdgePrune[sp * N_PERM8 + ep]);
            for (int depth2 = bound; depth1 + depth2 <= maxLength; depth2++) {
                if (phase2(cp, ep, sp, depth1, depth2, lastFace)) {
                    result = new ArrayList<>();
                    for (int i = 0; i < depth1 + depth2; i++) result.add(moves[i]);
                    return true;
                }
            }
            return false;
        }

        boolean phase2(int cp, int ep, int sp, int depth, int togo, int lastFace) {
            if (togo == 0) return cp == 0 && ep == 0 && sp == 0;
            for (int m : PHASE2_MOVES) {
                int face = m / 3;
                if (!allowedAfter(face, lastFace)) continue;
                int ncp = cornerPermMove[cp][m];
                int nep = udEdgePermMove[ep][m];
                int nsp = slicePermMove[sp][m];
                int bound = Math.max(slicePermCornerPrune[nsp * N_PERM8 + ncp], slicePermEdgePrune[nsp * N_PERM8 + nep]);
                if (bound > togo - 1) continue;
                moves[depth] = m;
                if (phase2(ncp, nep, nsp, depth + 1, togo - 1, face)) return true;
            }
            return false;
        }
    }
}
