package com.terracore.forge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ForgeMathTest {
    private static final double DELTA = 1e-6;

    @Test
    void edgeLastsHalfTheToolWithinLimits() {
        assertEquals(125, ForgeMath.edgeCapacity(250));
        assertEquals(32, ForgeMath.edgeCapacity(10));
        assertEquals(512, ForgeMath.edgeCapacity(2031));
    }

    @Test
    void fourStrokesSharpenAnyTool() {
        for (int maxDamage : new int[] {1, 59, 250, 1561, 2031}) {
            int capacity = ForgeMath.edgeCapacity(maxDamage);
            int edge = 0;
            for (int stroke = 0; stroke < ForgeMath.STROKES_TO_FULL; stroke++) {
                assertTrue(edge < capacity);
                edge = ForgeMath.sharpen(edge, capacity);
            }
            assertEquals(capacity, edge);
        }
    }

    @Test
    void bonusHoldsUntilHalfTheEdgeAndThenFades() {
        assertEquals(1, ForgeMath.keenness(100, 100), DELTA);
        assertEquals(1, ForgeMath.keenness(50, 100), DELTA);
        assertEquals(0.5, ForgeMath.keenness(25, 100), DELTA);
        assertEquals(0, ForgeMath.keenness(0, 100), DELTA);
    }

    @Test
    void metalHeatsInAFewStrokesAndNeverPassesTheLimit() {
        float celsius = ForgeMath.ROOM_CELSIUS;
        int strokes = 0;
        while (celsius < ForgeMath.QUENCH_CELSIUS) {
            celsius = ForgeMath.heated(celsius, 1);
            strokes++;
        }
        assertEquals(3, strokes);
        assertEquals(ForgeMath.MAX_CELSIUS, ForgeMath.heated(990, 1));
    }

    @Test
    void metalCoolsTowardTheRoom() {
        assertEquals(1000, ForgeMath.cooled(1000, 0, 1), 0.01);
        assertEquals(1000, ForgeMath.cooled(1000, 100_000, 0), 0.01);
        assertEquals(ForgeMath.ROOM_CELSIUS, ForgeMath.cooled(1000, 100_000, 1), 0.01);
        float tenSeconds = ForgeMath.cooled(1000, 200, 1);
        assertTrue(tenSeconds > ForgeMath.QUENCH_CELSIUS, "não dá tempo de chegar ao caldeirão: " + tenSeconds);
        assertTrue(ForgeMath.cooled(1000, 200, 2) < tenSeconds);
        assertTrue(ForgeMath.cooled(1000, 60 * 20, 1) < ForgeMath.QUENCH_CELSIUS, "um minuto depois ainda dava para temperar");
    }

    @Test
    void avoidedWearMatchesTheDurabilityBonus() {
        assertEquals(0, ForgeMath.wearAvoidance(0));
        Random random = new Random(3);
        double avoidance = ForgeMath.wearAvoidance(0.35);
        int uses = 0;
        for (int damage = 0; damage < 100_000; uses++) {
            damage += random.nextDouble() < avoidance ? 0 : 1;
        }
        assertEquals(1.35, uses / 100_000.0, 0.02);
    }

    @Test
    void componentsSurviveSaving() {
        MetalHeat heat = new MetalHeat(812.5F, 123_456);
        assertEquals(heat, MetalHeat.CODEC.parse(JsonOps.INSTANCE, MetalHeat.CODEC.encodeStart(JsonOps.INSTANCE, heat).getOrThrow()).getOrThrow());
        for (Tempering tempering : Tempering.values()) {
            assertEquals(tempering, Tempering.CODEC.parse(JsonOps.INSTANCE, Tempering.CODEC.encodeStart(JsonOps.INSTANCE, tempering).getOrThrow()).getOrThrow());
        }
        assertEquals(new Sharpness(9), Sharpness.CODEC.parse(JsonOps.INSTANCE, Sharpness.CODEC.encodeStart(JsonOps.INSTANCE, new Sharpness(9)).getOrThrow()).getOrThrow());
    }
}
