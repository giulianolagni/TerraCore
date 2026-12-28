package com.terracore.climate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.level.saveddata.WeatherData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Contagem da chuva, com o desconto de um tick que o jogo faz antes do mod. */
class PrecipitationCycleTest {
    private static final int COUNTDOWN = 1200;

    /** Ticks até a chuva começar ou parar, ou o limite se isso não acontecer. */
    private static int ticksToChange(boolean raining, double multiplier, int limit) {
        WeatherData weather = new WeatherData(0, COUNTDOWN, 0, raining, false);
        for (int tick = 1; tick <= limit; tick++) {
            weather.setRainTime(weather.getRainTime() - 1);
            if (weather.getRainTime() == 0) {
                return tick;
            }
            PrecipitationCycle.advance(weather, multiplier);
        }
        return limit;
    }

    @ParameterizedTest
    @CsvSource({"false, 1, 1200", "false, 2, 600", "false, 5, 240", "false, 0.5, 2400", "true, 1, 1200", "true, 4, 2400", "true, 0.25, 600"})
    void countdownFollowsTheMultiplier(boolean raining, double multiplier, int expected) {
        assertEquals(expected, ticksToChange(raining, multiplier, 10 * COUNTDOWN), 5);
    }

    @Test
    void zeroStopsTheRainAndNeverStartsIt() {
        WeatherData weather = new WeatherData(0, COUNTDOWN, 0, true, false);
        PrecipitationCycle.advance(weather, 0);
        assertFalse(weather.isRaining());
        assertEquals(10 * COUNTDOWN, ticksToChange(false, 0, 10 * COUNTDOWN));
    }

    @Test
    void forcedClearWeatherIsUntouched() {
        WeatherData weather = new WeatherData(500, 1, 0, false, false);
        PrecipitationCycle.advance(weather, 5);
        assertEquals(500, weather.getClearWeatherTime());
        assertEquals(1, weather.getRainTime());
    }

    @Test
    void theNextDurationIsStillDrawnByTheGame() {
        WeatherData weather = new WeatherData(0, 0, 0, true, false);
        PrecipitationCycle.advance(weather, 5);
        assertEquals(0, weather.getRainTime());
        assertTrue(weather.isRaining());
    }
}
