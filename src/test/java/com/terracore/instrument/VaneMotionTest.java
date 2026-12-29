package com.terracore.instrument;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.climate.Wind;
import org.junit.jupiter.api.Test;

/** A seta aponta para o lado de onde o vento vem, vira aos poucos e balança mais no vento forte. */
class VaneMotionTest {
    private static final double GALE = 0.9;

    private static VaneMotion settled(Wind wind) {
        VaneMotion motion = new VaneMotion(0);
        for (int tick = 0; tick < 200; tick++) {
            motion.tick(wind, true, tick, 0);
        }
        return motion;
    }

    /** Desvio médio em relação à direção do vento, em graus, ao longo de dez segundos. */
    private static double shaking(double speed) {
        Wind wind = new Wind(1, speed);
        VaneMotion motion = settled(wind);
        double sum = 0;
        for (int tick = 200; tick < 400; tick++) {
            motion.tick(wind, true, tick, 0);
            sum += Math.abs(Math.toDegrees(VaneMotion.difference(motion.angle(), 1 + Math.PI)));
        }
        return sum / 200;
    }

    @Test
    void pointsIntoTheWind() {
        for (double angle = 0; angle < 2 * Math.PI; angle += 0.5) {
            double error = Math.toDegrees(VaneMotion.difference(settled(new Wind(angle, GALE)).angle(), angle + Math.PI));
            assertTrue(Math.abs(error) < 30, "erro de " + error + "° com o vento a " + angle);
        }
    }

    @Test
    void turnsSmoothlyByTheShortestWay() {
        VaneMotion motion = settled(new Wind(0.1, GALE));
        double before = motion.angle();
        double travelled = 0;
        for (int tick = 200; tick < 400; tick++) {
            double last = motion.angle();
            motion.tick(new Wind(2 * Math.PI - 0.6, GALE), true, tick, 0);
            assertTrue(Math.abs(motion.angle() - last) < Math.toRadians(20), "salto de " + Math.toDegrees(motion.angle() - last) + "°");
            assertEquals(last, motion.angle(0), 1e-9);
            assertEquals(motion.angle(), motion.angle(1), 1e-9);
            travelled = Math.max(travelled, Math.abs(motion.angle() - before));
        }
        assertTrue(travelled < Math.PI, "deu a volta pelo lado longo: " + travelled);
    }

    @Test
    void galesShakeItHarder() {
        double breeze = shaking(0.1);
        double gale = shaking(GALE);
        assertTrue(gale > 3 * breeze, "brisa " + breeze + "°, vendaval " + gale + "°");
        assertTrue(gale < 25, "o vendaval faz a seta girar sem rumo: " + gale + "°");
    }

    @Test
    void keepsTheLastHeadingInCalmAndStopsUnderARoof() {
        VaneMotion motion = settled(new Wind(1, GALE));
        for (int tick = 200; tick < 500; tick++) {
            motion.tick(Wind.CALM, true, tick, 0);
        }
        assertEquals(0, Math.toDegrees(VaneMotion.difference(motion.angle(), 1 + Math.PI)), 4);
        for (int tick = 500; tick < 900; tick++) {
            motion.tick(new Wind(4, GALE), false, tick, 0);
        }
        double still = motion.angle();
        motion.tick(new Wind(4, GALE), false, 900, 0);
        assertEquals(still, motion.angle(), 1e-6);
        assertEquals(0, VaneMotion.difference(still, 1 + Math.PI), 1e-3, "o vento não chega debaixo do teto");
    }

    @Test
    void startsAlreadyInPlace() {
        VaneMotion motion = new VaneMotion(0);
        motion.tick(new Wind(2, GALE), true, 0, 0);
        assertEquals(0, VaneMotion.difference(motion.angle(0), 2 + Math.PI), 1e-9);
    }
}
