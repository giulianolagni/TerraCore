package com.terracore.season;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

class CalendarDataTest {
    private static final long DAY = SeasonDate.TICKS_PER_DAY;

    @Test
    void newWorldStartsInTheConfiguredSeason() {
        for (Season season : Season.values()) {
            SeasonDate date = CalendarData.startingAt(season, 24, 0).dateAt(0, 24);
            assertEquals(SeasonPhase.of(season, SubSeason.EARLY), date.phase());
            assertEquals(1, date.year());
        }
    }

    @Test
    void existingWorldAlsoStartsAtTheBeginningOfTheSeason() {
        long clock = 500 * DAY + 6000;
        SeasonDate date = CalendarData.startingAt(Season.AUTUMN, 24, clock).dateAt(clock, 24);
        assertEquals(49, date.dayOfYear());
        assertEquals(6000, date.ticks() % DAY);
    }

    @Test
    void dateFollowsTheClock() {
        CalendarData data = CalendarData.startingAt(Season.SPRING, 24, 0);
        assertEquals(SeasonPhase.EARLY_SUMMER, data.dateAt(24 * DAY, 24).phase());
        assertEquals(2, data.dateAt(96 * DAY, 24).year());
        assertFalse(data.isDirty(), "ler a data não deve causar salvamento");
    }

    @Test
    void settingTheDateMovesTheCalendarAndNotTheClock() {
        CalendarData data = CalendarData.startingAt(Season.SPRING, 24, 0);
        long clock = 10 * DAY + 1000;
        SeasonDate winter = data.dateAt(clock, 24).withPhase(SeasonPhase.MID_WINTER, 1000);
        data.setDate(winter, clock);
        assertTrue(data.isDirty());
        assertEquals(winter, data.dateAt(clock, 24));
        assertEquals(winter.dayOfYear() + 1, data.dateAt(clock + DAY, 24).dayOfYear());
    }

    @Test
    void rewindingTheClockNeverLeavesTheCalendar() {
        CalendarData data = CalendarData.startingAt(Season.SPRING, 24, 200 * DAY);
        SeasonDate date = data.dateAt(150 * DAY, 24);
        assertEquals(47, date.dayOfYear());
        assertEquals(1, date.year());
        assertEquals(48, data.dateAt(151 * DAY, 24).dayOfYear());
    }

    @Test
    void configChangeKeepsTheSeason() {
        CalendarData data = CalendarData.startingAt(Season.WINTER, 24, 0);
        assertEquals(SeasonPhase.EARLY_WINTER, data.dateAt(100, 24).phase());
        assertEquals(SeasonPhase.EARLY_WINTER, data.dateAt(100, 90).phase());
        assertEquals(Season.WINTER, data.dateAt(100, 1).phase().season());
    }

    @Test
    void savedCalendarIsRestored() {
        CalendarData data = CalendarData.startingAt(Season.SUMMER, 10, 0);
        data.setControlsClockRate(true);
        var tag = CalendarData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        CalendarData loaded = CalendarData.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(data.dateAt(12345, 10), loaded.dateAt(12345, 10));
        assertTrue(loaded.controlsClockRate());
    }

    /** Um mundo salvo com o servidor vazio, ou antes de essa pausa existir, precisa abrir com o relógio certo. */
    @Test
    void theHeldClockIsRemembered() {
        CalendarData data = CalendarData.startingAt(Season.SPRING, 24, 0);
        data.setHoldsClock(true);
        assertTrue(data.isDirty());
        var tag = (CompoundTag) CalendarData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        assertTrue(CalendarData.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().holdsClock());
        tag.remove("holds_clock");
        assertFalse(CalendarData.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().holdsClock());
    }
}
