package com.terraviva.agriculture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class IrrigationTest {
    @Test
    void droughtHalvesTheReachButWaterAlwaysWetsItsNeighbors() {
        assertEquals(4, Irrigation.droughtRadius(4, 0));
        assertEquals(2, Irrigation.droughtRadius(4, 1));
        assertEquals(2, Irrigation.droughtRadius(4, 6), "a seca não corta mais que a metade");
        assertEquals(1, Irrigation.droughtRadius(1, 1));
        assertEquals(0, Irrigation.droughtRadius(0, 1));
    }
}
