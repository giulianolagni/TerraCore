package com.terracore.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HumidityTest {
    @Test
    void deviationIsMeasuredFromThePlains() {
        assertEquals(-1, Humidity.deviation(0), 1e-9);
        assertEquals(0, Humidity.deviation(Humidity.NEUTRAL), 1e-9);
        assertEquals(1, Humidity.deviation(1), 1e-9);
        assertEquals(0.5, Humidity.deviation((1 + Humidity.NEUTRAL) / 2), 1e-9);
    }

    @Test
    void humidAirDriesSlowly() {
        assertEquals(1, Humidity.dryingFactor(Humidity.NEUTRAL), 1e-9);
        assertEquals(1.5, Humidity.dryingFactor(0), 1e-9);
        assertEquals(0.4, Humidity.dryingFactor(1), 1e-9);
        for (double humidity = 0.1; humidity <= 1; humidity += 0.1) {
            assertTrue(Humidity.dryingFactor(humidity) < Humidity.dryingFactor(humidity - 0.1), "umidade " + humidity);
        }
    }
}
