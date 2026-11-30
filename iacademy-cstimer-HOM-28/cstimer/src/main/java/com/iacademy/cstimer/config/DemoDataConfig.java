package com.iacademy.cstimer.config;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Random;
import com.iacademy.cstimer.entity.Authority;
import com.iacademy.cstimer.entity.Penalty;
import com.iacademy.cstimer.entity.Solve;
import com.iacademy.cstimer.entity.SolveSession;
import com.iacademy.cstimer.entity.User;
import com.iacademy.cstimer.repository.SolveRepository;
import com.iacademy.cstimer.repository.SolveSessionRepository;
import com.iacademy.cstimer.repository.UserRepository;
import com.iacademy.cstimer.scramble.ScrambleGenerator;
import com.iacademy.cstimer.service.UserDefaultsService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Demo data, only when {@code app.demo.enabled=true} (HOM-13 and HOM-43). Creates {@code demo@cstimer.test} with
 * "Session 1" (120 solves: 8 to 25 s, four +2, three DNF, some comments) and "Short session" (5 solves, so mo3 has
 * a value and ao100 shows "-").
 *
 * <p>Idempotent: the solves are only added while the account is untouched, meaning it has no solves at all and no
 * session called "Short session". After the first start that is never true again, so restarting never duplicates or
 * overwrites anything. Delete {@code data/cstimer.db} to get the sample data back.
 *
 * <p>The data is deterministic (fixed random seeds, solve times counted back from the moment of seeding), so the
 * statistics are the same on every machine apart from the dates.
 */
@Configuration
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoDataConfig {
    public static final String DEMO_EMAIL = "demo@cstimer.test";
    public static final String DEMO_PASSWORD = "Demo12345!";
    public static final String SHORT_SESSION_NAME = "Short session";
    public static final int MAIN_SESSION_SOLVES = 120;
    public static final int SHORT_SESSION_SOLVES = 5;
    private static final long SEED = 333L;

    @Bean CommandLineRunner demoData(UserRepository users, PasswordEncoder passwords, UserDefaultsService defaults,
                                     SolveSessionRepository sessions, SolveRepository solves,
                                     TransactionTemplate transaction) {
        return args -> transaction.executeWithoutResult(status -> {
            User demo = users.findByEmail(DEMO_EMAIL).orElseGet(() -> users.save(newDemoUser(passwords)));
            defaults.createFor(demo); // No-op when the account already has its session and settings.
            List<SolveSession> owned = sessions.findByUserIdOrderByIdAsc(demo.getId());
            boolean untouched = owned.stream().noneMatch(s -> s.getName().equals(SHORT_SESSION_NAME))
                    && owned.stream().allMatch(s -> solves.countBySessionId(s.getId()) == 0);
            if (!untouched || owned.isEmpty()) {
                return;
            }
            SolveSession main = owned.get(0);
            SolveSession shortSession = sessions.save(new SolveSession(demo, SHORT_SESSION_NAME));
            solves.saveAll(sampleSolves(main, MAIN_SESSION_SOLVES, new Random(SEED), Instant.now().minus(Duration.ofDays(3))));
            solves.saveAll(sampleSolves(shortSession, SHORT_SESSION_SOLVES, new Random(SEED + 1), Instant.now().minus(Duration.ofHours(2))));
        });
    }

    /**
     * Realistic practice times: mostly 11 to 17 s around 13.5 s, clamped to 8 to 25 s. In the long session every
     * 30th solve (from the 17th) is a +2 and solves 41, 71 and 113 are DNFs; a few solves have comments.
     */
    static List<Solve> sampleSolves(SolveSession session, int count, Random random, Instant start) {
        ScrambleGenerator scrambles = new ScrambleGenerator(random.nextLong());
        List<Solve> list = new ArrayList<>(count);
        Instant at = start;
        for (int i = 1; i <= count; i++) {
            long timeMs = Math.round(13_500 + random.nextGaussian() * 2_600);
            timeMs = Math.max(8_000, Math.min(25_000, timeMs));
            Solve solve = new Solve(session, timeMs, scrambles.generate(), Date.from(at));
            if (count > SHORT_SESSION_SOLVES) {
                if (i == 41 || i == 71 || i == 113) {
                    solve.setPenalty(Penalty.DNF);
                    solve.setComment("popped");
                } else if (i % 30 == 17) {
                    solve.setPenalty(Penalty.PLUS_TWO);
                    solve.setComment("AUF off by a quarter turn");
                } else if (i % 25 == 0) {
                    solve.setComment(i % 50 == 0 ? "nice F2L" : "lockup on PLL");
                }
            }
            list.add(solve);
            at = at.plusSeconds(25 + random.nextInt(40)); // one solve every 25 to 65 seconds
        }
        return list;
    }

    private User newDemoUser(PasswordEncoder passwords) {
        User user = new User();
        user.setFirstName("Demo"); user.setLastName("Cuber"); user.setEmail(DEMO_EMAIL);
        user.setPassword(passwords.encode(DEMO_PASSWORD));
        var roles = new ArrayList<Authority>(); roles.add(new Authority("ROLE_USER"));
        user.setAuthorities(roles);
        return user;
    }
}
