package com.terracore.season;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SolarCycleTest {
    private static final double MID_SPRING = 0.125;
    private static final double MID_SUMMER = 0.375;
    private static final double MID_AUTUMN = 0.625;
    private static final double MID_WINTER = 0.875;

    @Test
    void summerDaysAreLongAndWinterNightsAreLong() {
        assertEquals(0.625, SolarCycle.daylightFraction(MID_SUMMER, 1), 1e-9);
        assertEquals(0.375, SolarCycle.daylightFraction(MID_WINTER, 1), 1e-9);
        assertEquals(0.5, SolarCycle.daylightFraction(MID_SPRING, 1), 1e-9);
        assertEquals(0.5, SolarCycle.daylightFraction(MID_AUTUMN, 1), 1e-9);
    }

    @Test
    void daylightChangesGradually() {
        for (int day = 0; day < 96; day++) {
            double today = SolarCycle.daylightFraction(day / 96.0, 1);
            double tomorrow = SolarCycle.daylightFraction((day + 1) / 96.0, 1);
            assertTrue(Math.abs(today - tomorrow) < 0.01, "salto no dia " + day);
        }
    }

    @Test
    void multiplierZeroKeepsVanillaLength() {
        for (double progress = 0; progress < 1; progress += 0.05) {
            assertEquals(1, SolarCycle.clockRate(SolarCycle.daylightFraction(progress, 0), true));
            assertEquals(1, SolarCycle.clockRate(SolarCycle.daylightFraction(progress, 0), false));
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, 0.5, 1, 2, 3, 100})
    void fullCycleAlwaysTakesOneDay(double multiplier) {
        for (double progress : new double[] {0, MID_SUMMER, 0.5, MID_WINTER}) {
            double daylight = SolarCycle.daylightFraction(progress, multiplier);
            float dayRate = SolarCycle.clockRate(daylight, true);
            float nightRate = SolarCycle.clockRate(daylight, false);
            // O jogo não consegue salvar velocidades nulas ou negativas.
            assertTrue(dayRate > 0 && nightRate > 0);
            assertEquals(24000, 12000 / dayRate + 12000 / nightRate, 0.1);
        }
    }

    @Test
    void sunsetSplitsTheClock() {
        assertTrue(SolarCycle.isDaytime(0));
        assertTrue(SolarCycle.isDaytime(11999));
        assertFalse(SolarCycle.isDaytime(12000));
        assertFalse(SolarCycle.isDaytime(23999));
        assertTrue(SolarCycle.isDaytime(24000 * 7L));
    }
}
