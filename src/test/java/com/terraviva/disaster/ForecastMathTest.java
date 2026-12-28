package com.terraviva.disaster;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** Sinal da estação, pressão do barômetro e duração por extenso. */
class ForecastMathTest {
    private static final long HORIZON = 48000;

    @Test
    void theSignalGrowsAsTheDisasterApproaches() {
        assertEquals(0, ForecastMath.warningSignal(HORIZON + 1, HORIZON));
        assertEquals(1, ForecastMath.warningSignal(HORIZON, HORIZON));
        assertEquals(14, ForecastMath.warningSignal(0, HORIZON));
        int previous = 0;
        for (long ticks = HORIZON; ticks >= 0; ticks -= 100) {
            int signal = ForecastMath.warningSignal(ticks, HORIZON);
            assertTrue(signal >= previous && signal < ForecastMath.ACTIVE_SIGNAL);
            previous = signal;
        }
    }

    @Test
    void pressureFallsBeforeStormsAndRisesBeforeHeat() {
        for (DisasterType type : DisasterType.values()) {
            assertEquals(ForecastMath.NORMAL_PRESSURE, ForecastMath.pressure(type, HORIZON, HORIZON));
            assertEquals(ForecastMath.NORMAL_PRESSURE, ForecastMath.pressure(type, 2 * HORIZON, HORIZON));
            int peak = ForecastMath.pressure(type, 0, HORIZON);
            assertEquals(type == DisasterType.HEAT_WAVE, peak > ForecastMath.NORMAL_PRESSURE);
            assertTrue(peak > 960 && peak < 1050, "pressão irreal: " + peak);
        }
    }

    @Test
    void durationsAreRoundedUpToHours() {
        assertDuration(1, "terraviva.forecast.hours", 1L);
        assertDuration(23000, "terraviva.forecast.hours", 23L);
        assertDuration(24000, "terraviva.forecast.days", 1L, 0L);
        assertDuration(47500, "terraviva.forecast.days", 2L, 0L);
        assertDuration(28000, "terraviva.forecast.days", 1L, 4L);
    }

    private static void assertDuration(long ticks, String key, Object... arguments) {
        var contents = (TranslatableContents) ForecastText.duration(ticks).getContents();
        assertEquals(key, contents.getKey());
        assertEquals(List.of(arguments), List.of(contents.getArgs()));
    }
}
