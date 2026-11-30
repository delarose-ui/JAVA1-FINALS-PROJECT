package com.iacademy.cstimer.stats;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import com.iacademy.cstimer.entity.Penalty;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

// HOM-28: pure-Java statistics. No Spring context, no database; runs in well under a second.
class StatsCalculatorTests {

    // ---- helpers ----

    private static SolveTime t(long ms) { return SolveTime.of(ms); }
    private static SolveTime plus2(long ms) { return new SolveTime(ms, Penalty.PLUS_TWO); }
    private static SolveTime dnf(long ms) { return new SolveTime(ms, Penalty.DNF); }
    private static StatValue ms(long ms) { return StatValue.time(ms); }

    /** Solves with the given raw times, oldest first. */
    private static List<SolveTime> times(long... ms) {
        List<SolveTime> list = new ArrayList<>();
        for (long value : ms) {
            list.add(t(value));
        }
        return list;
    }

    /** {@code count} solves of the same time. */
    private static List<SolveTime> same(int count, long ms) {
        List<SolveTime> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(t(ms));
        }
        return list;
    }

    /** Solves of 1, 2, ... n seconds. */
    private static List<SolveTime> seconds(int n) {
        List<SolveTime> list = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            list.add(t(i * 1000L));
        }
        return list;
    }

    private static SessionStats stats(List<SolveTime> solves) {
        return StatsCalculator.calculate(solves);
    }

    // ---- empty and tiny lists ----

    @Test void anEmptyListHasCountZeroAndNothingElse() {
        SessionStats s = stats(List.of());
        assertThat(s.count()).isEqualTo(0);
        assertThat(s.dnfCount()).isEqualTo(0);
        assertThat(s.single().current()).isNull();
        assertThat(s.single().best()).isNull();
        assertThat(s.single().worst()).isNull();
        assertThat(s.mo3().current()).isNull();
        assertThat(s.mo3().best()).isNull();
        assertThat(s.ao100().current()).isNull();
        assertThat(s.ao100().best()).isNull();
        assertThat(s.sessionMean()).isNull();
        assertThat(s.sessionAverage()).isNull();
    }

    @Test void oneSolveHasSinglesAndAMeanButNoMo3Ao100OrAverage() {
        SessionStats s = stats(times(12340));
        assertThat(s.count()).isEqualTo(1);
        assertThat(s.dnfCount()).isEqualTo(0);
        assertThat(s.single().current()).isEqualTo(ms(12340));
        assertThat(s.single().best()).isEqualTo(ms(12340));
        assertThat(s.single().worst()).isEqualTo(ms(12340));
        assertThat(s.mo3().current()).isNull();
        assertThat(s.mo3().best()).isNull();
        assertThat(s.ao100().current()).isNull();
        assertThat(s.sessionMean()).isEqualTo(ms(12340));
        assertThat(s.sessionAverage()).isNull();
    }

    @Test void twoSolvesStillHaveNoMo3OrSessionAverage() {
        SessionStats s = stats(times(10000, 12000));
        assertThat(s.mo3().current()).isNull();
        assertThat(s.sessionAverage()).isNull();
        assertThat(s.sessionMean()).isEqualTo(ms(11000));
        assertThat(s.single().current()).isEqualTo(ms(12000));
        assertThat(s.single().best()).isEqualTo(ms(10000));
        assertThat(s.single().worst()).isEqualTo(ms(12000));
    }

    @Test void exactlyThreeSolvesGiveAMo3AndASessionAverageThatIsTheMedian() {
        SessionStats s = stats(times(10000, 30000, 20000));
        assertThat(s.mo3().current()).isEqualTo(ms(20000));
        assertThat(s.mo3().best()).isEqualTo(ms(20000));
        // 3 solves: one fastest and one slowest are dropped, only the middle one is left
        assertThat(s.sessionAverage()).isEqualTo(ms(20000));
        assertThat(s.sessionMean()).isEqualTo(ms(20000));
        assertThat(s.ao100().current()).isNull();
    }

    // ---- single ----

    @Test void singleIsTheLastBestAndWorstSolve() {
        SessionStats s = stats(times(12000, 9000, 15000, 11000));
        assertThat(s.single().current()).isEqualTo(ms(11000));
        assertThat(s.single().best()).isEqualTo(ms(9000));
        assertThat(s.single().worst()).isEqualTo(ms(15000));
    }

    @Test void aPlusTwoCountsTwoSecondsEverywhere() {
        SessionStats s = stats(List.of(plus2(10000), t(11000), t(13000)));
        assertThat(s.single().current()).isEqualTo(ms(13000));
        assertThat(s.single().best()).isEqualTo(ms(11000)); // 10000 + 2000 = 12000, so 11000 is faster
        assertThat(s.single().worst()).isEqualTo(ms(13000));
        assertThat(s.mo3().current()).isEqualTo(ms(12000)); // (12000 + 11000 + 13000) / 3
        assertThat(s.sessionMean()).isEqualTo(ms(12000));
        assertThat(stats(List.of(plus2(9000))).single().current()).isEqualTo(ms(11000));
    }

    @Test void singleIgnoresDnfsExceptWhenItIsTheLastSolve() {
        SessionStats s = stats(List.of(t(12000), dnf(5000), t(9000), dnf(2000)));
        assertThat(s.single().current()).isEqualTo(StatValue.DNF);
        assertThat(s.single().best()).isEqualTo(ms(9000)); // a DNF's raw time never counts
        assertThat(s.single().worst()).isEqualTo(ms(12000));
        assertThat(s.dnfCount()).isEqualTo(2);
        assertThat(s.count()).isEqualTo(4);
    }

    // ---- mo3 ----

    @Test void mo3UsesTheLastThreeSolvesAndItsBestScansEveryWindow() {
        SessionStats s = stats(times(5000, 5000, 5000, 20000, 20000, 20000));
        assertThat(s.mo3().current()).isEqualTo(ms(20000));
        assertThat(s.mo3().best()).isEqualTo(ms(5000));
    }

    @Test void aDnfInTheLatestMo3WindowMakesItDnfButTheBestSkipsDnfWindows() {
        SessionStats s = stats(List.of(t(10000), t(11000), t(12000), dnf(1000)));
        assertThat(s.mo3().current()).isEqualTo(StatValue.DNF);  // 11000, 12000, DNF
        assertThat(s.mo3().best()).isEqualTo(ms(11000));          // 10000, 11000, 12000
    }

    @Test void mo3IsRoundedHalfUp() {
        // 1000, 1000, 1001 -> 1000.33 -> 1000;  1000, 1001, 1001 -> 1000.67 -> 1001
        assertThat(stats(times(1000, 1000, 1001)).mo3().current()).isEqualTo(ms(1000));
        assertThat(stats(times(1000, 1001, 1001)).mo3().current()).isEqualTo(ms(1001));
    }

    // ---- session mean ----

    @Test void sessionMeanExcludesDnfsAndRoundsHalfUp() {
        assertThat(stats(List.of(t(10000), dnf(99999), t(20000))).sessionMean()).isEqualTo(ms(15000));
        assertThat(stats(times(1000, 1001)).sessionMean()).isEqualTo(ms(1001)); // 1000.5 rounds up
        assertThat(stats(times(1000, 1000, 1001)).sessionMean()).isEqualTo(ms(1000)); // 1000.33 rounds down
    }

    // ---- session average (trimmed) ----

    @Test void sessionAverageDropsFivePercentRoundedUpFromBothEnds() {
        // 20 solves: trim = ceil(1.0) = 1 -> drop 1s and 20s, average 2..19 = 10.5 s
        assertThat(stats(seconds(20)).sessionAverage()).isEqualTo(ms(10500));
        // 21 solves: trim = ceil(1.05) = 2 -> drop 1,2 and 20,21, average 3..19 = 11 s
        assertThat(stats(seconds(21)).sessionAverage()).isEqualTo(ms(11000));
        // 4 solves: trim = 1 -> only the two middle solves are left
        assertThat(stats(times(500, 1000, 1001, 5000)).sessionAverage()).isEqualTo(ms(1001)); // 1000.5 rounds up
    }

    @Test void aSingleDnfInsideTheTrimRangeIsDroppedAsTheWorstSolve() {
        // 20 solves of 1..20 s with the 10 s solve a DNF. trim = 1: the fastest (1 s) and the DNF are dropped.
        List<SolveTime> solves = seconds(20);
        solves.set(9, dnf(10000));
        // kept: 2..9 and 11..20 = 199 s over 18 solves = 11055.56 ms -> 11056
        assertThat(stats(solves).sessionAverage()).isEqualTo(ms(11056));
        assertThat(stats(solves).dnfCount()).isEqualTo(1);
    }

    @Test void moreDnfsThanTheTrimCountMakeTheSessionAverageDnf() {
        List<SolveTime> solves = seconds(20);
        solves.set(3, dnf(4000));
        solves.set(15, dnf(16000)); // 2 DNFs, trim is 1
        assertThat(stats(solves).sessionAverage()).isEqualTo(StatValue.DNF);
        assertThat(stats(solves).sessionMean()).isNotNull(); // the mean still ignores them
    }

    @Test void aDnfIsTheSlowestSoItTakesTheSlowTrimSlotAndTheFastestRealSolveIsStillDropped() {
        List<SolveTime> solves = seconds(20);
        solves.set(0, dnf(1000)); // the first solve is the DNF; the order of solves does not matter
        // sorted: 2..20 s, DNF. trim = 1: drop 2 s (fastest) and the DNF (slowest) -> average of 3..20 s = 11.5 s
        assertThat(stats(solves).sessionAverage()).isEqualTo(ms(11500));
    }

    @Test void anAllDnfListHasDnfSinglesAndNoMeans() {
        SessionStats s = stats(List.of(dnf(1000), dnf(2000), dnf(3000), dnf(4000), dnf(5000)));
        assertThat(s.count()).isEqualTo(5);
        assertThat(s.dnfCount()).isEqualTo(5);
        assertThat(s.single().current()).isEqualTo(StatValue.DNF);
        assertThat(s.single().best()).isEqualTo(StatValue.DNF);
        assertThat(s.single().worst()).isEqualTo(StatValue.DNF);
        assertThat(s.mo3().current()).isEqualTo(StatValue.DNF);
        assertThat(s.mo3().best()).isEqualTo(StatValue.DNF);
        assertThat(s.sessionAverage()).isEqualTo(StatValue.DNF);
        assertThat(s.sessionMean()).isNull(); // no solve with a time to average
        assertThat(s.ao100().current()).isNull();
    }

    // ---- ao100 ----

    @Test void ao100IsNullWith99SolvesAndExistsWithExactly100() {
        assertThat(stats(seconds(99)).ao100().current()).isNull();
        assertThat(stats(seconds(99)).ao100().best()).isNull();
        SessionStats s = stats(seconds(100));
        // trim = 5: drop 1..5 s and 96..100 s, average 6..95 s = 50.5 s
        assertThat(s.ao100().current()).isEqualTo(ms(50500));
        assertThat(s.ao100().best()).isEqualTo(ms(50500));
    }

    @Test void ao100UsesTheLast100SolvesAndItsBestScansEveryWindow() {
        // 91 solves of 10 s followed by 10 of 20 s (101 solves).
        List<SolveTime> solves = same(91, 10000);
        solves.addAll(same(10, 20000));
        SessionStats s = stats(solves);
        // latest window = solves 2..101: 90 fast + 10 slow; drop 5 fast and 5 slow; 85 fast + 5 slow over 90
        // = 950000 / 90 = 10555.56 -> 10556
        assertThat(s.ao100().current()).isEqualTo(ms(10556));
        // first window = solves 1..100: 91 fast + 9 slow; drop 5 fast and 5 slow; 86 fast + 4 slow over 90
        // = 940000 / 90 = 10444.44 -> 10444
        assertThat(s.ao100().best()).isEqualTo(ms(10444));
    }

    @Test void ao100WithUpToFiveDnfsIsStillANumberAndSixIsDnf() {
        List<SolveTime> five = same(95, 10000);
        for (int i = 0; i < 5; i++) five.add(dnf(1));
        assertThat(stats(five).ao100().current()).isEqualTo(ms(10000));

        List<SolveTime> six = same(94, 10000);
        for (int i = 0; i < 6; i++) six.add(dnf(1));
        assertThat(stats(six).ao100().current()).isEqualTo(StatValue.DNF);
        assertThat(stats(six).ao100().best()).isEqualTo(StatValue.DNF); // the only window has 6 DNFs
    }

    @Test void aDnfWindowOfAo100DoesNotHideAnEarlierGoodWindow() {
        List<SolveTime> solves = same(100, 10000);       // first window: all good
        for (int i = 0; i < 6; i++) solves.add(dnf(1));   // later windows contain up to 6 DNFs
        SessionStats s = stats(solves);
        assertThat(s.ao100().current()).isEqualTo(StatValue.DNF);
        assertThat(s.ao100().best()).isEqualTo(ms(10000));
    }

    @Test void aPlusTwoCountsInsideAo100() {
        List<SolveTime> solves = same(99, 10000);
        solves.add(plus2(10000)); // the one slow solve is trimmed away as the slowest
        assertThat(stats(solves).ao100().current()).isEqualTo(ms(10000));
        List<SolveTime> allPlusTwo = new ArrayList<>();
        for (int i = 0; i < 100; i++) allPlusTwo.add(plus2(10000));
        assertThat(stats(allPlusTwo).ao100().current()).isEqualTo(ms(12000));
    }

    // ---- input is not modified, bad input ----

    @Test void theInputListIsNotChanged() {
        List<SolveTime> solves = times(3000, 1000, 2000, 5000, 4000);
        List<SolveTime> copy = new ArrayList<>(solves);
        stats(solves);
        assertThat(solves).isEqualTo(copy);
    }

    @Test void aNegativeTimeIsRejectedWhenTheSolveIsBuilt() {
        boolean rejected = false;
        try {
            SolveTime.of(-1);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        assertThat(rejected).isTrue();
    }

    // ---- no ao5 and no ao12 ----

    @Test void theResultTypeHasExactlyTheAgreedStatsAndNoAo5OrAo12() {
        TreeSet<String> names = new TreeSet<>();
        collectComponentNames(SessionStats.class, names);
        assertThat(new ArrayList<>(names)).isEqualTo(List.of("ao100", "best", "count", "current", "dnfCount", "mo3",
                "sessionAverage", "sessionMean", "single", "worst"));
        for (String name : names) {
            assertThat(name.toLowerCase().matches(".*ao_?(5|12)(?!\\d).*")).isFalse();
        }
    }

    @Test void theCalculatorsOnlyPublicMethodsAreCalculateAndTrendSoNoOtherAverageCanBeRequested() {
        TreeSet<String> publicMethods = new TreeSet<>();
        for (Method method : StatsCalculator.class.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                publicMethods.add(method.getName());
            }
        }
        assertThat(new ArrayList<>(publicMethods)).isEqualTo(List.of("calculate", "trend"));
    }

    private static void collectComponentNames(Class<?> type, TreeSet<String> names) {
        for (RecordComponent component : type.getRecordComponents()) {
            names.add(component.getName());
            if (component.getType().isRecord() && component.getType() != StatValue.class) {
                collectComponentNames(component.getType(), names);
            }
        }
    }
}
