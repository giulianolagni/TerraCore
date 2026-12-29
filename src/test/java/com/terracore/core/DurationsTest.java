package com.terracore.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class DurationsTest {
    private static Component text(String unit, Object... args) {
        return Component.translatable("terracore.duration." + unit, args);
    }

    @Test
    void shortTimesAreRealSecondsRoundedUp() {
        assertEquals(text("seconds", 0L), Durations.describe(0));
        assertEquals(text("seconds", 1L), Durations.describe(1), "ainda falta um pouco");
        assertEquals(text("seconds", 10L), Durations.describe(200));
        assertEquals(text("minutes", 1L, 0L), Durations.describe(1200));
        assertEquals(text("minutes", 2L, 5L), Durations.describe(2500));
    }

    @Test
    void longTimesAreGameDaysAndHours() {
        assertEquals(text("minutes", 20L, 0L), Durations.describe(23999));
        assertEquals(text("days", 1L, 0L), Durations.describe(24000));
        assertEquals(text("days", 2L, 13L), Durations.describe(2 * 24000 + 12500));
    }
}
