package com.terracore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Contas de cor e de vento, que não dependem de classes do cliente. */
class SeasonalVisualsTest {
    private static final int GREEN = 0xFF59AE30;

    @ParameterizedTest
    @EnumSource(SeasonalTint.class)
    void tintIsGradualAllYear(SeasonalTint palette) {
        int steps = 96;
        for (int step = 0; step < steps; step++) {
            int today = palette.apply(GREEN, (double) step / steps, 1);
            int tomorrow = palette.apply(GREEN, (double) ((step + 1) % steps) / steps, 1);
            assertEquals(0xFF, today >>> 24, "o canal alfa deve ser mantido");
            for (int shift = 0; shift <= 16; shift += 8) {
                int difference = Math.abs((today >> shift & 0xFF) - (tomorrow >> shift & 0xFF));
                assertTrue(difference <= 16, palette + " salta " + difference + " no passo " + step);
            }
        }
    }

    @Test
    void autumnTurnsLeavesOrangeAndSummerKeepsThemGreen() {
        assertEquals(GREEN, SeasonalTint.FOLIAGE.apply(GREEN, 0.375, 1));
        int autumn = SeasonalTint.FOLIAGE.apply(GREEN, 0.625, 1);
        assertTrue((autumn >> 16 & 0xFF) > (autumn >> 8 & 0xFF), "o vermelho deve superar o verde");
    }

    @Test
    void strengthZeroKeepsTheColorAndHighStrengthIsLimited() {
        assertEquals(GREEN, SeasonalTint.FOLIAGE.apply(GREEN, 0.625, 0));
        assertEquals(0xFFFF8C28, SeasonalTint.FOLIAGE.apply(GREEN, 0.625, 2));
    }

    @Test
    void onlyBiomesWithSeasonsAreTinted() {
        assertEquals(1, SeasonalTint.biomeStrength(0.8), 1e-6);
        assertEquals(1, SeasonalTint.biomeStrength(0.25), 1e-6);
        assertEquals(0, SeasonalTint.biomeStrength(0.95), 1e-6);
        assertEquals(0, SeasonalTint.biomeStrength(2), 1e-6);
        assertEquals(0, SeasonalTint.biomeStrength(-0.7), 1e-6);
    }

    @Test
    void leavesFallOnlyAroundAutumn() {
        assertEquals(1, WindGusts.autumnIntensity(0.625));
        assertTrue(WindGusts.autumnIntensity(0.51) > 0);
        assertEquals(0, WindGusts.autumnIntensity(0.125));
        assertEquals(0, WindGusts.autumnIntensity(0.375));
        assertEquals(0, WindGusts.autumnIntensity(0.875));
    }

    @Test
    void gustsAreMoreFrequentInMidAutumn() {
        assertTrue(countGusts(1) > 2 * countGusts(0.2));
    }

    @Test
    void gustStrengthStaysInRange() {
        WindGusts wind = new WindGusts();
        RandomSource random = RandomSource.create(7);
        double strongest = 0;
        for (int tick = 0; tick < 5000; tick++) {
            wind.tick(1, random);
            assertTrue(wind.strength() >= 0 && wind.strength() <= 1);
            strongest = Math.max(strongest, wind.strength());
        }
        assertTrue(strongest > 0.99);
    }

    private static int countGusts(double intensity) {
        WindGusts wind = new WindGusts();
        RandomSource random = RandomSource.create(42);
        int gusts = 0;
        for (int tick = 0; tick < 100_000; tick++) {
            gusts += wind.tick(intensity, random) ? 1 : 0;
        }
        return gusts;
    }
}
