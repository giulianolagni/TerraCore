package com.terraviva.thermal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClimateControlTest {
    private static final int FULL = ClimateSuit.CAPACITY;
    private static final double COMFORTABLE = (BodyMath.COMFORT_LOW + BodyMath.COMFORT_HIGH) / 2;

    private static ClimateControl regulate(double surroundings, int pieces, int charge) {
        return ClimateControl.regulate(surroundings, Insulation.NONE, 0, pieces, charge, 1, 1);
    }

    @Test
    void comfortCostsNothing() {
        assertEquals(ClimateControl.IDLE, regulate(COMFORTABLE, 4, FULL));
        assertEquals(ClimateControl.IDLE, regulate(-30, 4, 0), "sem carga");
        assertEquals(ClimateControl.IDLE, regulate(-30, 0, FULL), "sem peças");
    }

    @Test
    void aFullSetReachesComfortInABlizzardAndInTheDesert() {
        ClimateControl cold = regulate(-30, 4, FULL);
        assertEquals(BodyMath.COMFORT_LOW + 30, cold.cold(), 1e-4);
        assertEquals(0, cold.heat());
        ClimateControl hot = regulate(50, 4, FULL);
        assertEquals(50 - BodyMath.COMFORT_HIGH, hot.heat(), 1e-4);
        assertEquals(0, hot.cold());
    }

    @Test
    void eachPieceHasALimit() {
        assertEquals(ClimateControl.DEGREES_PER_PIECE, regulate(-100, 1, FULL).cold(), 1e-4);
        assertEquals(4 * ClimateControl.DEGREES_PER_PIECE, regulate(-100, 4, FULL).cold(), 1e-4);
    }

    @Test
    void clothesAndToleranceSaveCharge() {
        int bare = regulate(-20, 4, FULL).spent();
        assertTrue(ClimateControl.regulate(-20, new Insulation(10, 0), 0, 4, FULL, 1, 1).spent() < bare);
        assertTrue(ClimateControl.regulate(-20, Insulation.NONE, 5, 4, FULL, 1, 1).spent() < bare);
        assertEquals(ClimateControl.IDLE, ClimateControl.regulate(-20, new Insulation(100, 0), 0, 4, FULL, 1, 1));
    }

    @Test
    void consumptionFollowsTimeAndConfigAndNeverExceedsTheCharge() {
        int second = regulate(-30, 4, FULL).spent();
        assertEquals(10 * second, ClimateControl.regulate(-30, Insulation.NONE, 0, 4, FULL, 10, 1).spent(), 10);
        ClimateControl free = ClimateControl.regulate(-30, Insulation.NONE, 0, 4, FULL, 1, 0);
        assertEquals(0, free.spent());
        assertTrue(free.cold() > 0);
        assertEquals(3, regulate(-30, 4, 3).spent());
    }
}
