package com.terraviva.shelter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SmokeMathTest {
    /** Segundos até a exposição chegar ao limite, ou -1 se ela nunca chega. */
    private static int secondsTo(double threshold, double smoke, int volume) {
        double exposure = 0;
        for (int second = 1; second <= 3600; second++) {
            exposure = SmokeMath.next(exposure, smoke, volume, 1);
            if (exposure >= threshold) {
                return second;
            }
        }
        return -1;
    }

    @Test
    void campfireInASmallRoomGivesTimeToReact() {
        int coughing = secondsTo(SmokeMath.COUGHING, 1, 64);
        int suffocating = secondsTo(SmokeMath.SUFFOCATING, 1, 64);
        assertTrue(coughing >= 20, "tosse em " + coughing);
        assertTrue(suffocating - coughing >= 30, "do aviso ao dano: " + (suffocating - coughing));
        assertTrue(suffocating <= 120, "dano em " + suffocating);
    }

    @Test
    void tinyRoomsDoNotSuffocateInstantly() {
        assertTrue(secondsTo(SmokeMath.SUFFOCATING, 1, 2) >= 10);
    }

    @Test
    void largeHallsNeverFill() {
        assertEquals(-1, secondsTo(SmokeMath.COUGHING, 1, 400));
    }

    @Test
    void cleanAirClearsTheLungs() {
        assertEquals(0, SmokeMath.next(1, 0, 0, 20), 1e-9);
        assertTrue(SmokeMath.next(1, 0, 0, 5) < 1);
        assertEquals(1, SmokeMath.next(1, 5, 16, 100));
    }

    @Test
    void radiantHeatFadesWithDistance() {
        assertEquals(1, RadiantHeat.falloff(0, 5));
        assertEquals(1, RadiantHeat.falloff(1, 5));
        assertTrue(RadiantHeat.falloff(3, 5) > RadiantHeat.falloff(4, 5));
        assertEquals(0, RadiantHeat.falloff(6, 5));
        assertTrue(RadiantHeat.falloff(6, 10) > 0, "uma fonte de longo alcance vai além das comuns");
    }
}
