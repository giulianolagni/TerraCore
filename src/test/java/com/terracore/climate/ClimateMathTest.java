package com.terracore.climate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.level.biome.Biome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClimateMathTest {
    private static final long AFTERNOON = 8000;
    private static final long BEFORE_DAWN = 20000;

    @ParameterizedTest
    @CsvSource({"0.15, 0", "0.8, 20", "2.0, 36", "-0.5, -13", "0.475, 10"})
    void convertsTheMinecraftScale(double temperature, double celsius) {
        assertEquals(celsius, ClimateMath.toCelsius(temperature), 1e-6);
    }

    @Test
    void conversionNeverDecreases() {
        double last = ClimateMath.toCelsius(-2);
        for (double temperature = -2; temperature <= 3; temperature += 0.01) {
            double celsius = ClimateMath.toCelsius(temperature);
            assertTrue(celsius >= last, "em " + temperature);
            last = celsius;
        }
    }

    @Test
    void afternoonIsWarmestAndDryNightsAreColder() {
        assertEquals(4, ClimateMath.dayNightOffset(AFTERNOON, false), 1e-6);
        assertEquals(-6, ClimateMath.dayNightOffset(BEFORE_DAWN, false), 1e-6);
        assertEquals(-18, ClimateMath.dayNightOffset(BEFORE_DAWN, true), 1e-6);
        assertEquals(ClimateMath.dayNightOffset(AFTERNOON, true), ClimateMath.dayNightOffset(AFTERNOON + 5 * 24000, true), 1e-6);
    }

    @Test
    void sunWarmsOnlyWithoutPrecipitation() {
        assertTrue(ClimateMath.weatherOffset(Biome.Precipitation.NONE, true) > 0);
        assertEquals(0, ClimateMath.weatherOffset(Biome.Precipitation.NONE, false));
        assertTrue(ClimateMath.weatherOffset(Biome.Precipitation.RAIN, true) < 0);
        assertTrue(ClimateMath.weatherOffset(Biome.Precipitation.SNOW, true) < 0);
    }

    @Test
    void depthLeadsToAStableTemperature() {
        assertEquals(-10, ClimateMath.underground(-10, 0), 1e-6);
        assertEquals(-10, ClimateMath.underground(-10, -30), 1e-6);
        assertEquals(1, ClimateMath.underground(-10, 10), 1e-6);
        assertEquals(ClimateMath.UNDERGROUND_CELSIUS, ClimateMath.underground(-10, 40), 1e-6);
        assertEquals(ClimateMath.UNDERGROUND_CELSIUS, ClimateMath.underground(40, 40), 1e-6);
    }

    @Test
    void groundLevelIgnoresOutliers() {
        assertEquals(64, GroundLevel.median(new int[] {64, 63, 64, 120, 65, 64, 64, 5}));
        assertEquals(70, GroundLevel.median(new int[] {70}));
    }

    @Test
    void precipitationMultiplierChangesFrequencyAndDuration() {
        assertEquals(1, ClimateMath.precipitationCountdownSpeed(false, 1));
        assertEquals(1, ClimateMath.precipitationCountdownSpeed(true, 1));
        assertEquals(4, ClimateMath.precipitationCountdownSpeed(false, 4), "a chuva deve chegar quatro vezes mais cedo");
        assertEquals(0.5, ClimateMath.precipitationCountdownSpeed(true, 4), "e durar o dobro");
        assertEquals(0, ClimateMath.precipitationCountdownSpeed(false, 0));
        assertEquals(1, ClimateMath.precipitationDuration(0), "um evento por comando mantém a duração");
    }
}
