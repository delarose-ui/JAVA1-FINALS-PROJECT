package com.iacademy.cstimer.cube;

import java.util.HashMap;
import java.util.Map;

/**
 * The 18 face moves of a 3x3 cube in standard notation: a face letter alone is a clockwise quarter turn seen from
 * that face, a letter with ' is counterclockwise, and a letter with 2 is a half turn.
 */
public enum Move {
    U('U', 1), U_PRIME('U', 3), U2('U', 2),
    R('R', 1), R_PRIME('R', 3), R2('R', 2),
    F('F', 1), F_PRIME('F', 3), F2('F', 2),
    D('D', 1), D_PRIME('D', 3), D2('D', 2),
    L('L', 1), L_PRIME('L', 3), L2('L', 2),
    B('B', 1), B_PRIME('B', 3), B2('B', 2);

    private static final Map<String, Move> BY_NOTATION = new HashMap<>();

    static {
        for (Move move : values()) {
            BY_NOTATION.put(move.notation(), move);
        }
    }

    private final char face;
    private final int quarterTurns; // clockwise quarter turns: 1, 2 or 3 (3 = counterclockwise)

    Move(char face, int quarterTurns) {
        this.face = face;
        this.quarterTurns = quarterTurns;
    }

    public char face() {
        return face;
    }

    /** Number of clockwise quarter turns: 1 for X, 2 for X2, 3 for X'. */
    public int quarterTurns() {
        return quarterTurns;
    }

    /** Standard notation, for example "R", "R'" or "R2". */
    public String notation() {
        return switch (quarterTurns) {
            case 1 -> String.valueOf(face);
            case 2 -> face + "2";
            default -> face + "'";
        };
    }

    /** The move that undoes this one: R <-> R', and R2 is its own inverse. */
    public Move inverse() {
        int inverseTurns = (4 - quarterTurns) % 4;
        for (Move move : values()) {
            if (move.face == face && move.quarterTurns == inverseTurns) {
                return move;
            }
        }
        throw new IllegalStateException("No inverse for " + this);
    }

    /**
     * Parses one move such as "U", "R'" or "F2".
     *
     * @throws IllegalArgumentException with the offending text and the list of valid moves
     */
    public static Move parse(String text) {
        Move move = text == null ? null : BY_NOTATION.get(text);
        if (move == null) {
            throw new IllegalArgumentException("Invalid move '" + text + "'. Valid moves: " + validMoves());
        }
        return move;
    }

    private static String validMoves() {
        StringBuilder list = new StringBuilder();
        for (Move move : values()) {
            if (list.length() > 0) list.append(' ');
            list.append(move.notation());
        }
        return list.toString();
    }
}
