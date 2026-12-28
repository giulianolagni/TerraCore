package com.terracore.disaster;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import com.terracore.season.Season;
import com.terracore.season.SeasonDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.stream.LongStream;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Fila da previsão, com um calendário simulado que começa na primavera no tick zero. */
class ForecastQueueTest {
    private static final long DAY = SeasonDate.TICKS_PER_DAY;
    private static final long LEAD = 2 * DAY;
    private static final int DURATION = 24000;
    private static final int SEASON_DAYS = 24;

    private static LongFunction<Season> calendar(int daysPerSeason) {
        return ticks -> Season.values()[(int) (Math.floorMod(ticks, SeasonDate.ticksPerYear(daysPerSeason)) / (daysPerSeason * DAY))];
    }

    private static ForecastQueue.Rules rules(double frequency, int minDays, int daysPerSeason, Set<DisasterType> enabled) {
        return new ForecastQueue.Rules(type -> frequency, minDays, daysPerSeason, LEAD, enabled::contains, type -> DURATION);
    }

    private static ForecastQueue.Rules defaults() {
        return rules(1, 10, SEASON_DAYS, EnumSet.allOf(DisasterType.class));
    }

    private static ForecastQueue plan(long clock, ForecastQueue.Rules rules, int daysPerSeason, long seed) {
        return ForecastQueue.EMPTY.refreshed(clock, rules, calendar(daysPerSeason), RandomSource.create(seed));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3, 24, 90})
    void eventsMatchTheirSeasonAndRespectTheIntervals(int daysPerSeason) {
        for (long seed = 0; seed < 200; seed++) {
            long clock = seed * 7919 * 13;
            ForecastQueue queue = plan(clock, rules(1, 10, daysPerSeason, EnumSet.allOf(DisasterType.class)), daysPerSeason, seed);
            assertEquals(ForecastQueue.LENGTH, queue.events().size());
            long previousEnd = clock;
            for (PlannedDisaster event : queue.events()) {
                assertEquals(event.type().season(), calendar(daysPerSeason).apply(event.startsAt()));
                assertTrue(event.startsAt() - clock >= LEAD, "sem antecedência");
                assertTrue(event.startsAt() - previousEnd >= 10 * DAY, "perto demais do anterior");
                assertEquals(event.type().startHour(), Math.floorMod(event.startsAt(), DAY));
                previousEnd = event.startsAt() + DURATION;
            }
        }
    }

    @Test
    void eventsEndInsideTheirSeasonWhenTheyFit() {
        for (long seed = 0; seed < 200; seed++) {
            for (PlannedDisaster event : plan(seed * DAY, defaults(), SEASON_DAYS, seed).events()) {
                assertEquals(event.type().season(), calendar(SEASON_DAYS).apply(event.startsAt() + DURATION - 1));
            }
        }
    }

    @Test
    void aStableQueueIsNotRebuilt() {
        ForecastQueue queue = plan(0, defaults(), SEASON_DAYS, 1);
        assertSame(queue, queue.refreshed(1, defaults(), calendar(SEASON_DAYS), RandomSource.create(2)));
        assertSame(queue, queue.refreshed(DAY, defaults(), calendar(SEASON_DAYS), RandomSource.create(3)));
    }

    @Test
    void pastEventsLeaveAndTheOthersStay() {
        ForecastQueue queue = plan(0, defaults(), SEASON_DAYS, 1);
        PlannedDisaster first = queue.events().getFirst();
        ForecastQueue later = queue.refreshed(first.startsAt(), defaults(), calendar(SEASON_DAYS), RandomSource.create(2));
        assertEquals(queue.events().subList(1, 3), later.events().subList(0, 2));
        assertEquals(ForecastQueue.LENGTH, later.events().size());
    }

    @Test
    void eventsStartOnTimeOrUpToADayLate() {
        ForecastQueue queue = plan(0, defaults(), SEASON_DAYS, 1);
        PlannedDisaster first = queue.events().getFirst();
        assertTrue(queue.due(first.startsAt() - 1).isEmpty());
        assertEquals(first, queue.due(first.startsAt()).orElseThrow());
        assertEquals(first, queue.due(first.startsAt() + ForecastQueue.MAX_DELAY).orElseThrow());
        assertTrue(queue.due(first.startsAt() + ForecastQueue.MAX_DELAY + 1).isEmpty());
    }

    @Test
    void theHorizonLimitsWhatIsPredicted() {
        ForecastQueue queue = plan(0, defaults(), SEASON_DAYS, 1);
        PlannedDisaster first = queue.events().getFirst();
        assertEquals(List.of(first), queue.within(first.startsAt() - LEAD, LEAD));
        assertEquals(List.of(), queue.within(first.startsAt() - LEAD - 1, LEAD));
        assertEquals(queue.events(), queue.within(0, Long.MAX_VALUE));
    }

    /** Se um comando muda a data, a fila é refeita e continua com a antecedência prometida. */
    @Test
    void changingTheCalendarReplansWithNotice() {
        ForecastQueue queue = plan(0, defaults(), SEASON_DAYS, 1);
        long clock = queue.events().getFirst().startsAt() - 100;
        LongFunction<Season> shifted = ticks -> calendar(SEASON_DAYS).apply(ticks + 2 * SEASON_DAYS * DAY);
        ForecastQueue replanned = queue.refreshed(clock, defaults(), shifted, RandomSource.create(5));
        assertNotEquals(queue, replanned);
        for (PlannedDisaster event : replanned.events()) {
            assertEquals(event.type().season(), shifted.apply(event.startsAt()));
            assertTrue(event.startsAt() - clock >= LEAD);
        }
    }

    @Test
    void turningTheClockBackReplansDistantEvents() {
        ForecastQueue queue = plan(1000 * DAY, defaults(), SEASON_DAYS, 1);
        ForecastQueue replanned = queue.refreshed(0, defaults(), calendar(SEASON_DAYS), RandomSource.create(1));
        assertTrue(replanned.events().getFirst().startsAt() < 200 * DAY);
    }

    @Test
    void disabledTypesNeverAppear() {
        for (DisasterType only : DisasterType.values()) {
            ForecastQueue queue = plan(0, rules(1, 10, SEASON_DAYS, EnumSet.of(only)), SEASON_DAYS, 1);
            assertEquals(ForecastQueue.LENGTH, queue.events().size());
            assertTrue(queue.events().stream().allMatch(event -> event.type() == only));
        }
        assertTrue(plan(0, rules(1, 10, SEASON_DAYS, Set.of()), SEASON_DAYS, 1).events().isEmpty());
        ForecastQueue queue = plan(0, defaults(), SEASON_DAYS, 1);
        DisasterType first = queue.events().getFirst().type();
        ForecastQueue without = queue.refreshed(0, rules(1, 10, SEASON_DAYS, EnumSet.complementOf(EnumSet.of(first))), calendar(SEASON_DAYS), RandomSource.create(1));
        assertFalse(without.events().stream().anyMatch(event -> event.type() == first));
    }

    @Test
    void frequencyScalesTheIntervalAndZeroEmptiesTheQueue() {
        assertTrue(averageStart(4) < averageStart(1));
        assertTrue(averageStart(1) < averageStart(0.25));
        ForecastQueue queue = plan(0, defaults(), SEASON_DAYS, 1);
        assertTrue(queue.refreshed(0, rules(0, 10, SEASON_DAYS, EnumSet.allOf(DisasterType.class)), calendar(SEASON_DAYS), RandomSource.create(1)).events().isEmpty());
    }

    private static double averageStart(double frequency) {
        return LongStream.range(0, 100)
                .map(seed -> plan(0, rules(frequency, 1, SEASON_DAYS, EnumSet.allOf(DisasterType.class)), SEASON_DAYS, seed).events().getLast().startsAt())
                .average().orElseThrow();
    }

    @Test
    void survivesSaving() {
        ForecastQueue queue = plan(0, defaults(), SEASON_DAYS, 1);
        var json = ForecastQueue.CODEC.encodeStart(JsonOps.INSTANCE, queue).getOrThrow();
        assertEquals(queue, ForecastQueue.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    private static ForecastQueue.Rules wetness(double frequency) {
        return new ForecastQueue.Rules(type -> type.isPrecipitation() ? frequency : 1, 1, SEASON_DAYS, LEAD, type -> true, type -> DURATION);
    }

    private static long wetEvents(double frequency) {
        return LongStream.range(0, 200).boxed().flatMap(seed -> plan(seed * 5 * DAY, wetness(frequency), SEASON_DAYS, seed).events().stream())
                .filter(event -> event.type().isPrecipitation()).count();
    }

    @Test
    void eachTypeHasItsOwnFrequency() {
        long normal = wetEvents(1);
        assertTrue(wetEvents(3) > normal * 1.2, "monções e nevascas deveriam ser mais comuns");
        assertTrue(wetEvents(0.4) < normal * 0.8, "monções e nevascas deveriam ser mais raras");
        assertEquals(0, wetEvents(0));
        assertEquals(ForecastQueue.LENGTH, plan(0, wetness(0), SEASON_DAYS, 1).events().size(), "os outros eventos continuam");
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.2, 1, 5})
    void aQueueWithMixedFrequenciesIsStable(double frequency) {
        for (long seed = 0; seed < 100; seed++) {
            ForecastQueue queue = plan(seed * DAY, wetness(frequency), SEASON_DAYS, seed);
            assertSame(queue, queue.refreshed(seed * DAY + 1, wetness(frequency), calendar(SEASON_DAYS), RandomSource.create(seed + 1)));
        }
    }
}
