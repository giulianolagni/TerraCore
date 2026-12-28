package com.terracore.instrument;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Escala e sinal do termômetro de parede. */
class ThermometerMathTest {
    @Test
    void scaleIsProportional() {
        for (int reading = 0; reading <= ThermometerMath.MAX_READING; reading++) {
            assertEquals(reading, ThermometerMath.reading(-20 + 4 * reading));
        }
        assertEquals(0, ThermometerMath.reading(-60));
        assertEquals(15, ThermometerMath.reading(90));
    }

    @Test
    void readingDoesNotFlickerBetweenMarks() {
        int reading = ThermometerMath.next(20, 0);
        assertEquals(10, reading);
        for (int i = 0; i < 20; i++) {
            assertEquals(reading, ThermometerMath.next(i % 2 == 0 ? 21.9 : 22.1, reading), "a leitura oscilou");
        }
        assertEquals(11, ThermometerMath.next(23, reading));
        assertEquals(9, ThermometerMath.next(17, reading));
    }

    @Test
    void extremesAreReachable() {
        assertEquals(0, ThermometerMath.next(-80, 1));
        assertEquals(15, ThermometerMath.next(120, 14));
        for (int from = 0; from <= ThermometerMath.MAX_READING; from++) {
            for (double celsius = -30; celsius <= 50; celsius += 0.7) {
                assertTrue(Math.abs(ThermometerMath.next(celsius, from) - ThermometerMath.reading(celsius)) <= 1);
            }
        }
    }
}
