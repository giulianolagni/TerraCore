package com.terraviva.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FootprintMathTest {
    private static final double PLAYER_WIDTH = 0.6;

    @Test
    void walkingAlternatesFeetOncePerStride() {
        double stride = FootprintMath.stride(PLAYER_WIDTH);
        var walk = new FootprintMath.Walk(0, 0);
        int prints = 0;
        boolean lastFoot = walk.isLeft();
        for (int step = 1; step <= 100; step++) {
            if (walk.advanceTo(step * 0.1, 0, stride)) {
                prints++;
                assertNotEquals(lastFoot, walk.isLeft());
                lastFoot = walk.isLeft();
            }
        }
        assertEquals(12, prints, "dez blocos a 0,8 bloco por passada");
    }

    @Test
    void standingAndTeleportingLeaveNothing() {
        var walk = new FootprintMath.Walk(0, 0);
        assertFalse(walk.advanceTo(0.1, 0.1, 0.72));
        assertFalse(walk.advanceTo(500, 0, 0.72), "teleporte");
        assertTrue(walk.advanceTo(501, 0, 0.72), "a passada recomeça de onde chegou");
    }

    @Test
    void shapeFollowsTheBody() {
        assertTrue(FootprintMath.isUpright(PLAYER_WIDTH, 1.8));
        assertFalse(FootprintMath.isUpright(0.9, 1.4), "vaca");
        assertFalse(FootprintMath.isUpright(0.6, 0.85), "lobo");
        assertTrue(FootprintMath.halfSize(0.1) > 0);
        assertTrue(FootprintMath.halfSize(4) <= 0.3F);
    }

    @Test
    void printsFadeAwayCompletely() {
        assertEquals(1, FootprintMath.opacity(0, 600));
        assertEquals(1, FootprintMath.opacity(300, 600));
        assertTrue(FootprintMath.opacity(500, 600) < 1);
        assertEquals(0, FootprintMath.opacity(600, 600));
    }
}
