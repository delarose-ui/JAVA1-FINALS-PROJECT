package com.iacademy.cstimer.scramble.twophase;

import java.security.SecureRandom;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Random-state scrambles with the tables built off the request thread (HOM-44). Until the tables are ready, or if
 * building them failed, {@link #tryGenerate()} returns null and the caller falls back to a random-move scramble.
 */
public final class RandomStateScrambler {
    /** Target length. Almost every position has a solution this short within the time limit. */
    static final int TARGET_LENGTH = 22;
    /** Hard limit from the ticket: a random-state scramble is never longer than this. */
    public static final int MAX_LENGTH = 25;
    private static final long TARGET_TIME_NANOS = 150_000_000L;

    private final CompletableFuture<TwoPhaseSolver> solver;
    private final Random random;

    /** Starts building the tables on {@code executor} right away. */
    public RandomStateScrambler(Executor executor) {
        this(CompletableFuture.supplyAsync(TwoPhaseSolver::new, executor), new SecureRandom());
    }

    RandomStateScrambler(CompletableFuture<TwoPhaseSolver> solver, Random random) {
        this.solver = solver;
        this.random = random;
    }

    /** For tests: a scrambler whose table build always fails, as if it ran out of memory. */
    public static RandomStateScrambler failed() {
        return new RandomStateScrambler(CompletableFuture.failedFuture(new IllegalStateException("table build failed")),
                new SecureRandom());
    }

    /** For tests: a scrambler whose tables are still being built. */
    public static RandomStateScrambler stillBuilding() {
        return new RandomStateScrambler(new CompletableFuture<>(), new SecureRandom());
    }

    /** True once the tables are built. */
    public boolean isReady() {
        return solver.isDone() && !solver.isCompletedExceptionally();
    }

    /** True if building the tables failed; random-move is then used for good. */
    public boolean hasFailed() {
        return solver.isCompletedExceptionally();
    }

    /** A random-state scramble of at most 25 moves, or null if the tables are not available (yet). */
    public String tryGenerate() {
        if (!isReady()) return null;
        TwoPhaseSolver ready = solver.join();
        CubieCube cube;
        synchronized (random) {
            cube = CubieCube.random(random);
        }
        String scramble = ready.scrambleFor(cube, TARGET_LENGTH, System.nanoTime() + TARGET_TIME_NANOS);
        return scramble != null ? scramble : ready.scrambleFor(cube, MAX_LENGTH, Long.MAX_VALUE);
    }

    /** Waits for the tables; for tests and warm-up only. */
    public void awaitReady() {
        try {
            solver.join();
        } catch (RuntimeException ignored) {
            // hasFailed() reports it.
        }
    }
}
