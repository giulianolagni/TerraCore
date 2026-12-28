package com.terracore.agriculture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class FarmingMathTest {
    private static final float DELTA = 1e-4F;

    @Test
    void naturalSoilKeepsVanillaGrowthAndYield() {
        assertEquals(1, FarmingMath.growthFactor(FarmingMath.NATURAL_FERTILITY));
        assertEquals(1, FarmingMath.yieldFactor(FarmingMath.NATURAL_FERTILITY));
    }

    @Test
    void richerSoilAlwaysGrowsAndYieldsMore() {
        for (int fertility = 1; fertility <= FarmingMath.MAX_FERTILITY; fertility++) {
            assertTrue(FarmingMath.growthFactor(fertility) > FarmingMath.growthFactor(fertility - 1));
            assertTrue(FarmingMath.yieldFactor(fertility) > FarmingMath.yieldFactor(fertility - 1));
        }
        assertEquals(0.4, FarmingMath.growthFactor(0), DELTA);
        assertEquals(1.3, FarmingMath.growthFactor(100), DELTA);
        assertEquals(0.6, FarmingMath.yieldFactor(0), DELTA);
        assertEquals(1.4, FarmingMath.yieldFactor(100), DELTA);
    }

    @Test
    void restRestoresExhaustedSoilInFiveDaysAndNoFurther() {
        assertEquals(10, FarmingMath.rested(0, FarmingMath.TICKS_PER_DAY, 1), DELTA);
        assertEquals(50, FarmingMath.rested(0, 5 * FarmingMath.TICKS_PER_DAY, 1), DELTA);
        assertEquals(50, FarmingMath.rested(0, 500L * FarmingMath.TICKS_PER_DAY, 1), DELTA);
        assertEquals(90, FarmingMath.rested(90, FarmingMath.TICKS_PER_DAY, 1), DELTA);
        assertEquals(20, FarmingMath.rested(20, FarmingMath.TICKS_PER_DAY, 0), DELTA);
    }

    @Test
    void repeatingACropDrainsAndRotatingSparesTheSoil() {
        assertEquals(44, FarmingMath.harvested(50, 6, false, 1), DELTA);
        assertEquals(0, FarmingMath.harvested(2, 6, false, 1), DELTA);
        assertEquals(47, FarmingMath.harvested(44, 6, true, 1), DELTA);
        assertEquals(50, FarmingMath.harvested(49, 6, true, 1), DELTA);
        assertEquals(77, FarmingMath.harvested(80, 6, true, 1), DELTA);
        assertEquals(50, FarmingMath.harvested(51, 6, true, 1), DELTA);
    }

    @Test
    void randomRoundingKeepsTheAverage() {
        Random random = new Random(7);
        double sum = 0;
        for (int i = 0; i < 100_000; i++) {
            int rounded = FarmingMath.roundRandomly(2.3, random.nextDouble());
            assertTrue(rounded == 2 || rounded == 3);
            sum += rounded;
        }
        assertEquals(2.3, sum / 100_000, 0.02);
        assertEquals(0, FarmingMath.roundRandomly(0, 0));
        assertEquals(1, FarmingMath.roundRandomly(1, 0));
    }

    @Test
    void onlySevereColdKillsAndTheChanceIsCapped() {
        assertEquals(0, FarmingMath.frostChance(20));
        assertEquals(0, FarmingMath.frostChance(-3));
        assertEquals(0.1, FarmingMath.frostChance(-8), DELTA);
        assertEquals(0.2, FarmingMath.frostChance(-40), DELTA);
    }
}
