package com.terracore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Vapor da respiração, vaga-lumes e bordas da tela. */
class MicroEffectMathTest {
    @Test
    void breathShowsOnlyBelowTwoDegrees() {
        assertEquals(0, MicroEffectMath.vapor(20));
        assertEquals(0, MicroEffectMath.vapor(2));
        assertTrue(MicroEffectMath.vapor(1.9) > 0.3);
        assertTrue(MicroEffectMath.vapor(-5) > MicroEffectMath.vapor(0));
        assertEquals(1, MicroEffectMath.vapor(-40), 1e-9);
    }

    @Test
    void creaturesExhaleInTurns() {
        for (int id = 0; id < 40; id++) {
            int creature = id;
            assertEquals(8, IntStream.range(0, 60).filter(tick -> MicroEffectMath.exhales(creature, tick)).count());
        }
        assertTrue(IntStream.range(0, 40).filter(id -> MicroEffectMath.exhales(id, 100)).count() < 15, "o rebanho respira em coro");
    }

    @Test
    void firefliesNeedAWarmDryNight() {
        assertEquals(1, MicroEffectMath.fireflies(1, 0, 22), 1e-9);
        assertEquals(0, MicroEffectMath.fireflies(0, 0, 22), 1e-9);
        assertEquals(0, MicroEffectMath.fireflies(1, 1, 22), 1e-9);
        assertEquals(0, MicroEffectMath.fireflies(1, 0, 10), 1e-9);
        assertTrue(MicroEffectMath.fireflies(1, 0, 15) < 1);
    }

    @Test
    void edgesStayClearForAHealthyBody() {
        for (double body = 36; body <= 38; body += 0.1) {
            assertEquals(0, VignetteMath.frost(body), 1e-9);
            assertEquals(0, VignetteMath.heat(body), 1e-9);
        }
    }

    @Test
    void frostAndHeatGrowButNeverHideTheScreen() {
        for (double degrees = 0; degrees < 5; degrees += 0.5) {
            assertTrue(VignetteMath.frost(36 - degrees - 0.5) >= VignetteMath.frost(36 - degrees));
            assertTrue(VignetteMath.heat(38 + degrees + 0.5) >= VignetteMath.heat(38 + degrees));
        }
        assertTrue(VignetteMath.frost(30) > 0.5 && VignetteMath.frost(30) < 1);
        assertTrue(VignetteMath.heat(43) > 0.3 && VignetteMath.heat(43) < 1);
        assertEquals(0, VignetteMath.heat(30));
        assertEquals(0, VignetteMath.frost(43));
        for (int tick = 0; tick < 200; tick++) {
            double pulse = VignetteMath.pulse(tick);
            assertTrue(pulse >= 0.7 - 1e-9 && pulse <= 1 + 1e-9, "pulso " + pulse);
        }
    }
}
