package com.terracore.shelter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** O que se ouve de fora em cada tipo de lugar. */
class SoundMufflingTest {
    private static double audible(boolean enclosed, boolean ventilated, int skyLight, int depth) {
        return SoundMuffling.audible(enclosed, ventilated, skyLight, depth, 1);
    }

    @Test
    void wallsMuffleAndOpeningsLetSoundIn() {
        double outside = audible(false, false, 15, 0);
        double porch = audible(false, false, 0, 0);
        double openDoor = audible(true, true, 0, 0);
        double sealed = audible(true, false, 0, 0);
        assertEquals(1, outside, 1e-9);
        assertTrue(outside > porch && porch > openDoor && openDoor > sealed && sealed > 0, outside + " " + porch + " " + openDoor + " " + sealed);
        assertEquals(sealed, audible(true, false, 15, 0), 1e-9, "um teto de vidro também abafa");
    }

    @Test
    void forestShadeIsStillOutdoors() {
        assertEquals(1, audible(false, false, 9, 0), 1e-9);
        assertEquals(1, audible(false, false, 15, -40), 1e-9, "o alto de uma torre não é subterrâneo");
        assertEquals(1, audible(false, false, 15, 40), 1e-9, "o fundo de um desfiladeiro é aberto");
    }

    @Test
    void cavesFadeToSilence() {
        double previous = 2;
        for (int depth = 0; depth <= 16; depth++) {
            double volume = audible(false, false, 0, depth);
            assertTrue(volume < previous, "a " + depth + " blocos");
            previous = volume;
        }
        assertEquals(0, previous, 1e-9);
        assertEquals(0, audible(true, false, 0, 60), 1e-9);
    }

    @Test
    void strengthScalesTheEffect() {
        assertEquals(1, SoundMuffling.audible(true, false, 0, 30, 0), 1e-9);
        double full = SoundMuffling.audible(true, false, 0, 0, 1);
        assertEquals((1 + full) / 2, SoundMuffling.audible(true, false, 0, 0, 0.5), 1e-9);
    }
}
