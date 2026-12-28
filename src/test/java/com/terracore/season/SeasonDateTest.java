package com.terracore.season;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SeasonDateTest {
    private static final int DAY = SeasonDate.TICKS_PER_DAY;

    @Test
    void phasesAreSeasonTimesSubSeason() {
        assertEquals(SeasonPhase.COUNT, SeasonPhase.values().length);
        for (SeasonPhase phase : SeasonPhase.values()) {
            assertEquals(phase, SeasonPhase.of(phase.season(), phase.subSeason()));
            assertEquals(phase.subSeason() + "_" + phase.season(), phase.name());
        }
    }

    @Test
    void calendarStartsInEarlySpringOfYearOne() {
        SeasonDate date = new SeasonDate(0, 24);
        assertEquals(1, date.year());
        assertEquals(1, date.dayOfYear());
        assertEquals(96, date.daysPerYear());
        assertEquals(SeasonPhase.EARLY_SPRING, date.phase());
    }

    @Test
    void countsTheDaysUntilTheNextSeason() {
        assertEquals(24, new SeasonDate(0, 24).daysUntilNextSeason());
        assertEquals(1, new SeasonDate(24L * DAY - 1, 24).daysUntilNextSeason());
        assertEquals(24, new SeasonDate(24L * DAY, 24).daysUntilNextSeason());
        assertEquals(1, new SeasonDate(5L * DAY, 1).daysUntilNextSeason());
        assertEquals(Season.SPRING, Season.WINTER.next());
    }

    @Test
    void phaseChangesExactlyAtTheBoundary() {
        // Com 24 dias por estação, cada fase dura 8 dias.
        assertEquals(SeasonPhase.EARLY_SPRING, new SeasonDate(8L * DAY - 1, 24).phase());
        assertEquals(SeasonPhase.MID_SPRING, new SeasonDate(8L * DAY, 24).phase());
        assertEquals(SeasonPhase.LATE_SPRING, new SeasonDate(24L * DAY - 1, 24).phase());
        assertEquals(SeasonPhase.EARLY_SUMMER, new SeasonDate(24L * DAY, 24).phase());
    }

    @Test
    void yearRollsOverFromWinterToSpring() {
        SeasonDate lastTick = new SeasonDate(96L * DAY - 1, 24);
        assertEquals(SeasonPhase.LATE_WINTER, lastTick.phase());
        assertEquals(96, lastTick.dayOfYear());
        assertEquals(1, lastTick.year());
        SeasonDate nextTick = new SeasonDate(96L * DAY, 24);
        assertEquals(SeasonPhase.EARLY_SPRING, nextTick.phase());
        assertEquals(1, nextTick.dayOfYear());
        assertEquals(2, nextTick.year());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4, 24, 365})
    void everyPhaseOccursInOrder(int daysPerSeason) {
        Set<SeasonPhase> seen = EnumSet.noneOf(SeasonPhase.class);
        SeasonPhase previous = SeasonPhase.EARLY_SPRING;
        for (long ticks = 0; ticks < SeasonDate.ticksPerYear(daysPerSeason); ticks += 500) {
            SeasonPhase phase = new SeasonDate(ticks, daysPerSeason).phase();
            assertTrue(phase.ordinal() - previous.ordinal() <= 1 && phase.compareTo(previous) >= 0, previous + " → " + phase);
            seen.add(phase);
            previous = phase;
        }
        assertEquals(EnumSet.allOf(SeasonPhase.class), seen);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 24, 365})
    void settingAPhaseReachesItInTheSameYear(int daysPerSeason) {
        SeasonDate start = new SeasonDate(SeasonDate.ticksPerYear(daysPerSeason) * 3 + 1234, daysPerSeason);
        for (SeasonPhase phase : SeasonPhase.values()) {
            for (int timeOfDay : new int[] {0, 6000, 13000, 23999}) {
                SeasonDate date = start.withPhase(phase, timeOfDay);
                assertEquals(phase, date.phase());
                assertEquals(4, date.year());
                if (daysPerSeason >= 3) {
                    assertEquals(timeOfDay, date.ticks() % DAY, "o horário deve ser mantido");
                }
            }
        }
    }

    @Test
    void settingTheDayKeepsYearAndTime() {
        SeasonDate date = new SeasonDate(100L * DAY + 500, 24).withDayOfYear(50, 7000);
        assertEquals(50, date.dayOfYear());
        assertEquals(2, date.year());
        assertEquals(7000, date.ticks() % DAY);
        assertThrows(IllegalArgumentException.class, () -> date.withDayOfYear(0, 0));
        assertThrows(IllegalArgumentException.class, () -> date.withDayOfYear(97, 0));
    }

    @Test
    void changingSeasonLengthKeepsPositionInTheYear() {
        SeasonDate date = new SeasonDate(0, 24).withPhase(SeasonPhase.MID_AUTUMN, 3000);
        for (int daysPerSeason : new int[] {6, 48, 365}) {
            SeasonDate converted = date.withDaysPerSeason(daysPerSeason);
            assertEquals(SeasonPhase.MID_AUTUMN, converted.phase());
            assertEquals(date.year(), converted.year());
            assertEquals(3000, converted.ticks() % DAY);
        }
    }

    @Test
    void syncKeyChangesOnlyWithDayOrPhase() {
        SeasonDate morning = new SeasonDate(5L * DAY + 10, 24).startOfDayOrPhase();
        assertEquals(morning, new SeasonDate(5L * DAY + 23999, 24).startOfDayOrPhase());
        assertFalse(morning.equals(new SeasonDate(6L * DAY, 24).startOfDayOrPhase()));
        // Estação de um dia: três fases no mesmo dia.
        assertEquals(SeasonPhase.EARLY_SPRING, new SeasonDate(7999, 1).startOfDayOrPhase().phase());
        assertEquals(SeasonPhase.MID_SPRING, new SeasonDate(8000, 1).startOfDayOrPhase().phase());
    }

    @Test
    void invalidDatesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new SeasonDate(-1, 24));
        assertThrows(IllegalArgumentException.class, () -> new SeasonDate(0, 0));
    }
}
