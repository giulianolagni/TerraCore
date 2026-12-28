package com.terracore.expedition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Velocidade do trenó em cada piso, em blocos por segundo. */
class SledMathTest {
    private static final double WALKING = 4.3;
    private static final double SPRINTING = 5.6;

    /** Velocidade depois de um minuto conduzindo, com as mesmas contas que o trenó faz a cada tick. */
    private static double speed(float drag, int steering, int team, double slope) {
        Vec3 motion = Vec3.ZERO;
        for (int tick = 0; tick < 1200; tick++) {
            motion = SledMath.limit(motion.add(SledMath.thrust(steering, team, slope, 1), 0, 0), 1).scale(drag);
        }
        return motion.x * 20;
    }

    @Test
    void iceBeatsSnowAndSnowBeatsBareGround() {
        double ice = speed(SledMath.ON_ICE, 1, 0, 0);
        double snow = speed(SledMath.ON_SNOW, 1, 0, 0);
        double ground = speed(SledMath.ON_GROUND, 1, 0, 0);
        assertTrue(ice > 2 * snow && snow > 2 * ground, ice + " > " + snow + " > " + ground);
        assertTrue(ice > SPRINTING, "sozinho no gelo: " + ice);
        assertTrue(ground < WALKING / 2, "empurrando na terra: " + ground);
    }

    @Test
    void aTeamMakesSnowFast() {
        double one = speed(SledMath.ON_SNOW, 1, 1, 0);
        double four = speed(SledMath.ON_SNOW, 1, 4, 0);
        assertTrue(one > WALKING, "um lobo na neve: " + one);
        assertTrue(four > 2 * SPRINTING, "quatro lobos na neve: " + four);
        assertEquals(four, speed(SledMath.ON_SNOW, 1, 40, 0), 1e-9, "animais demais não somam");
        assertEquals(0, speed(SledMath.ON_SNOW, 0, 4, 0), 1e-9, "sem comando, os animais esperam");
    }

    @Test
    void slopesPushDownhillAndHoldUphill() {
        assertTrue(speed(SledMath.ON_SNOW, 0, 0, 0.5) > SPRINTING, "a ladeira leva o trenó sozinha");
        assertTrue(speed(SledMath.ON_SNOW, 1, 0, 0.5) > speed(SledMath.ON_SNOW, 1, 0, 0));
        assertTrue(speed(SledMath.ON_SNOW, 1, 0, -1) < 0, "sem animais, uma ladeira íngreme vence");
        assertEquals(SledMath.thrust(0, 0, 1, 1), SledMath.thrust(0, 0, 9, 1), 1e-9, "um penhasco não conta mais que uma ladeira");
    }

    @Test
    void speedIsCappedAndScaledByTheConfig() {
        Vec3 fast = SledMath.limit(new Vec3(3, -0.4, 4), 1);
        assertEquals(1.2, fast.horizontalDistance(), 1e-9);
        assertEquals(-0.4, fast.y, 1e-9, "a queda não é limitada");
        assertEquals(2.4, SledMath.limit(new Vec3(3, 0, 4), 2).horizontalDistance(), 1e-9);
        assertEquals(2 * SledMath.thrust(1, 2, 0.3, 1), SledMath.thrust(1, 2, 0.3, 2), 1e-9);
        assertEquals(new Vec3(0.1, 0, 0), SledMath.limit(new Vec3(0.1, 0, 0), 1));
    }

    @Test
    void dragMixesTheGroundUnderTheRunners() {
        assertEquals(0, SledMath.drag(0, 0, 0), "no ar");
        assertEquals(SledMath.ON_ICE, SledMath.drag(4, 0, 0), 1e-6);
        assertEquals((SledMath.ON_SNOW + SledMath.ON_GROUND) / 2, SledMath.drag(0, 2, 2), 1e-6);
    }

    @Test
    void theRopeOnlyPullsWhenTaut() {
        assertEquals(0, SledMath.tow(2.9, 1));
        assertTrue(SledMath.tow(4, 1) > 0 && SledMath.tow(6, 1) > SledMath.tow(4, 1));
        assertEquals(SledMath.tow(50, 1), SledMath.tow(500, 1), 1e-9);
    }
}
