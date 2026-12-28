package com.terracore.climate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Vetor de vento, rajadas e impulso sobre as entidades. */
class WindTest {
    private static final double GRIP = 0.03;

    @Test
    void theAngleGivesTheDirection() {
        assertEquals(1, new Wind(0, 1).directionX(), 1e-9);
        assertEquals(1, new Wind(Math.PI / 2, 1).directionZ(), 1e-9);
        assertEquals(72, new Wind(0, 1).kilometersPerHour(), 1e-9);
    }

    @Test
    void speedHasACeilingAndNeverIsNegative() {
        assertEquals(2, new Wind(0, 50).speed());
        assertEquals(0, new Wind(0, -1).speed());
        assertEquals(2, new Wind(0, 1).scaled(100).speed());
    }

    @Test
    void gustsVaryAroundTheAverageAndAreDeterministic() {
        Wind wind = new Wind(1, 0.9);
        double sum = 0;
        int ticks = 90 * 23;
        for (int tick = 0; tick < ticks; tick++) {
            double speed = wind.at(tick).speed();
            assertTrue(speed > 0.3 && speed < 1.5, "rajada fora do esperado: " + speed);
            sum += speed;
        }
        assertEquals(0.9, sum / ticks, 0.01);
        assertNotEquals(wind.at(0).speed(), wind.at(20).speed());
        assertEquals(wind.at(123456789L), wind.at(123456789L));
        assertEquals(Wind.CALM, Wind.CALM.at(50));
    }

    /** Nem sem atrito algum o corpo passa da velocidade do vento. */
    @ParameterizedTest
    @ValueSource(doubles = {0.1, 0.9, 2})
    void theWindNeverAcceleratesBeyondItself(double speed) {
        Wind wind = new Wind(0.7, speed);
        Vec3 motion = Vec3.ZERO;
        for (int tick = 0; tick < 2000; tick++) {
            motion = motion.add(WindPush.push(motion, wind, GRIP));
            assertTrue(motion.horizontalDistance() <= speed + 1e-9);
        }
        assertEquals(speed, motion.horizontalDistance(), 1e-3);
        assertEquals(0, motion.y);
    }

    @Test
    void headwindBrakesAndTailwindHelps() {
        Wind east = new Wind(0, 1);
        assertTrue(WindPush.push(new Vec3(-1, 0, 0), east, GRIP).x > WindPush.push(Vec3.ZERO, east, GRIP).x);
        assertEquals(Vec3.ZERO, WindPush.push(new Vec3(3, 0, 0), east, GRIP), "mais rápido que o vento, ele não segura");
        assertEquals(2 * GRIP, WindPush.push(new Vec3(-50, 0, 0), east, GRIP).x, 1e-9, "o impulso contrário tem teto");
    }
}
