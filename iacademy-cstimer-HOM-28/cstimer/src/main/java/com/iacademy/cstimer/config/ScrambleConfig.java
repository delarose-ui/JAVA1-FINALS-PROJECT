package com.iacademy.cstimer.config;

import java.util.concurrent.Executors;
import com.iacademy.cstimer.scramble.ScrambleGenerator;
import com.iacademy.cstimer.scramble.twophase.RandomStateScrambler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ScrambleConfig {
    /** One shared generator. It only holds a thread-safe {@link java.util.Random}, so concurrent requests are fine. */
    @Bean
    ScrambleGenerator scrambleGenerator() {
        return new ScrambleGenerator();
    }

    /**
     * Random-state scrambles (HOM-44). The two-phase tables (about one second) are built once, on a background
     * thread started here, so startup and requests never wait for them.
     */
    @Bean
    RandomStateScrambler randomStateScrambler() {
        return new RandomStateScrambler(Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "two-phase-tables");
            thread.setDaemon(true);
            return thread;
        }));
    }
}
