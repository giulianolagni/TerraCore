package com.terracore.season;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class SeasonStateTest {
    private static final double PLAINS = 0.8;
    private static final double TAIGA = 0.25;

    private static SeasonState at(SeasonPhase phase, double multiplier) {
        return SeasonState.of(new SeasonDate(0, 24).withPhase(phase, 0), multiplier);
    }

    private static boolean freezes(double biomeTemperature, SeasonPhase phase) {
        return biomeTemperature + at(phase, 1).temperatureOffset() < SeasonalClimate.FREEZING;
    }

    @Test
    void plainsFreezeAllWinterAndThawInSpring() {
        assertTrue(freezes(PLAINS, SeasonPhase.EARLY_WINTER));
        assertTrue(freezes(PLAINS, SeasonPhase.MID_WINTER));
        assertTrue(freezes(PLAINS, SeasonPhase.LATE_WINTER));
        assertFalse(freezes(PLAINS, SeasonPhase.MID_SPRING));
        assertFalse(freezes(PLAINS, SeasonPhase.MID_SUMMER));
        assertFalse(freezes(PLAINS, SeasonPhase.LATE_AUTUMN));
    }

    @Test
    void coldBiomesFreezeEarlierThanTemperateOnes() {
        assertTrue(freezes(TAIGA, SeasonPhase.LATE_AUTUMN));
        assertFalse(freezes(TAIGA, SeasonPhase.MID_SUMMER));
    }

    @Test
    void amplitudeMultiplierScalesTheOffset() {
        float normal = at(SeasonPhase.MID_WINTER, 1).temperatureOffset();
        assertTrue(normal < 0);
        assertEquals(normal * 2, at(SeasonPhase.MID_WINTER, 2).temperatureOffset(), 1e-6);
        assertEquals(0, at(SeasonPhase.MID_WINTER, 0).temperatureOffset(), 1e-6);
    }

    @Test
    void inactiveStateIsNeutral() {
        assertEquals(0, SeasonState.INACTIVE.temperatureOffset());
        for (Season season : Season.values()) {
            assertFalse(SeasonState.INACTIVE.is(season));
        }
    }

    @Test
    void payloadSurvivesTheNetwork() {
        for (SeasonState state : new SeasonState[] {SeasonState.INACTIVE, at(SeasonPhase.LATE_AUTUMN, 1.5)}) {
            var buffer = Unpooled.buffer();
            SeasonSyncPayload.STREAM_CODEC.encode(buffer, new SeasonSyncPayload(state));
            assertEquals(state, SeasonSyncPayload.STREAM_CODEC.decode(buffer).state());
            assertEquals(0, buffer.readableBytes());
        }
    }
}
