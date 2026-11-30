package com.iacademy.cstimer.cube;

/**
 * Builds the sticker permutation of every move from 3D geometry instead of typing 18 tables by hand.
 *
 * <p>Facelet index = face * 9 + row * 3 + column, faces in the order U R F D L B, each read row by row as the
 * face looks in the standard unfolded net (U on top, then L F R B across, D below). This is Kociemba's convention.
 * Axes: x points to R, y points to U, z points to F. A clockwise turn of a face (seen from outside) rotates the
 * layer by -90 degrees around that face's outward axis.
 */
final class MoveTables {
    private static final String FACE_ORDER = "URFDLB";

    // Outward normal of each face, in FACE_ORDER.
    private static final int[][] NORMALS = {
            {0, 1, 0}, {1, 0, 0}, {0, 0, 1}, {0, -1, 0}, {-1, 0, 0}, {0, 0, -1}
    };

    // PERMUTATIONS[moveOrdinal][target] = index of the facelet whose sticker ends up at target.
    private static final int[][] PERMUTATIONS = new int[Move.values().length][];

    static {
        int[][] quarterTurns = new int[6][];
        for (int face = 0; face < 6; face++) {
            quarterTurns[face] = clockwiseQuarterTurn(face);
        }
        for (Move move : Move.values()) {
            int[] quarter = quarterTurns[FACE_ORDER.indexOf(move.face())];
            int[] result = identity();
            for (int i = 0; i < move.quarterTurns(); i++) {
                result = then(result, quarter);
            }
            PERMUTATIONS[move.ordinal()] = result;
        }
    }

    private MoveTables() {}

    /** For each target facelet, the index of the facelet it takes its sticker from. */
    static int[] permutation(Move move) {
        return PERMUTATIONS[move.ordinal()];
    }

    private static int[] identity() {
        int[] identity = new int[54];
        for (int i = 0; i < 54; i++) identity[i] = i;
        return identity;
    }

    /** Permutation of applying {@code first}, then {@code second}. */
    private static int[] then(int[] first, int[] second) {
        int[] combined = new int[54];
        for (int target = 0; target < 54; target++) {
            combined[target] = first[second[target]];
        }
        return combined;
    }

    private static int[] clockwiseQuarterTurn(int face) {
        int[] source = identity();
        for (int index = 0; index < 54; index++) {
            int[] position = position(index);
            if (!inLayer(face, position)) continue;
            int[] normal = NORMALS[index / 9];
            int target = indexOf(rotate(face, position), rotate(face, normal));
            source[target] = index; // the sticker at 'index' moves to 'target'
        }
        return source;
    }

    /** Cubie coordinates (each -1, 0 or 1) of the sticker at a facelet index. */
    private static int[] position(int index) {
        int face = index / 9;
        int row = (index % 9) / 3;
        int col = index % 3;
        return switch (face) {
            case 0 -> new int[]{col - 1, 1, row - 1};   // U: top row is the back
            case 1 -> new int[]{1, 1 - row, 1 - col};   // R: left column is the front
            case 2 -> new int[]{col - 1, 1 - row, 1};   // F
            case 3 -> new int[]{col - 1, -1, 1 - row};  // D: top row is the front
            case 4 -> new int[]{-1, 1 - row, col - 1};  // L: right column is the front
            default -> new int[]{1 - col, 1 - row, -1}; // B: left column is the right side
        };
    }

    private static boolean inLayer(int face, int[] p) {
        int[] axis = NORMALS[face];
        return p[0] * axis[0] + p[1] * axis[1] + p[2] * axis[2] == 1;
    }

    /** Rotates a position or a normal by -90 degrees around the outward axis of the face (clockwise seen from outside). */
    private static int[] rotate(int face, int[] v) {
        int x = v[0], y = v[1], z = v[2];
        return switch (FACE_ORDER.charAt(face)) {
            case 'U' -> new int[]{-z, y, x};
            case 'D' -> new int[]{z, y, -x};
            case 'R' -> new int[]{x, z, -y};
            case 'L' -> new int[]{x, -z, y};
            case 'F' -> new int[]{y, -x, z};
            default -> new int[]{-y, x, z}; // 'B'
        };
    }

    private static int indexOf(int[] position, int[] normal) {
        for (int index = 0; index < 54; index++) {
            if (java.util.Arrays.equals(position(index), position) && java.util.Arrays.equals(NORMALS[index / 9], normal)) {
                return index;
            }
        }
        throw new IllegalStateException("No facelet at the rotated position");
    }
}
