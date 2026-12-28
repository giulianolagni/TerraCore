package com.terraviva.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terraviva.disaster.DisasterType;
import org.junit.jupiter.api.Test;

/** Distâncias e horários da neblina dos desastres. */
class FogMathTest {
    @Test
    void fogOnlyReducesTheDistance() {
        for (DisasterType type : DisasterType.values()) {
            float visibility = FogMath.visibility(type);
            assertEquals(256, FogMath.shorten(256, visibility, 0), 1e-3);
            assertEquals(visibility, FogMath.shorten(256, visibility, 1), 1e-3);
            float previous = 256;
            for (double density = 0; density <= 1; density += 0.05) {
                float distance = FogMath.shorten(256, visibility, density);
                assertTrue(distance <= previous + 1e-3);
                previous = distance;
            }
            assertEquals(5, FogMath.shorten(5, visibility, 1), "uma neblina mais densa não deve ser aberta");
        }
    }

    @Test
    void galeFogComesAtNight() {
        assertEquals(0, FogMath.density(DisasterType.GALE, 1, 6000));
        assertEquals(0.5, FogMath.density(DisasterType.GALE, 1, 13000), 1e-9);
        assertEquals(1, FogMath.density(DisasterType.GALE, 1, 18000));
        assertEquals(1, FogMath.density(DisasterType.GALE, 1, 18000 + 24000 * 500L));
        assertEquals(0, FogMath.density(DisasterType.GALE, 1, 23900));
        assertEquals(1, FogMath.density(DisasterType.BLIZZARD, 5, 6000), "a densidade tem teto");
    }

    @Test
    void fogStaysOutside() {
        assertEquals(1, FogMath.outdoors(15));
        assertEquals(0, FogMath.outdoors(8));
        assertEquals(0, FogMath.outdoors(0));
    }
}
