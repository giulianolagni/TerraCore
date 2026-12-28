package com.terracore.engineering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OvenMathTest {
    private static final double HOUR = 1000;
    private static final double EPSILON = 1e-9;

    @Test
    void oneCoalHeatsTheOvenAndTheBricksHoldItForHours() {
        OvenMath.State state = OvenMath.advance(new OvenMath.State(1600, 0), 1600, 1, 1);
        assertEquals(new OvenMath.State(0, 1), state);
        state = OvenMath.advance(state, 5 * HOUR, 1, 1);
        assertEquals(0.5, state.heat(), EPSILON);
        assertTrue(OvenMath.warmth(state) > 0);
        assertEquals(0, OvenMath.advance(state, 6 * HOUR, 1, 1).heat());
    }

    /** O chunk pode ficar descarregado: um salto precisa dar no mesmo que muitos passos. */
    @Test
    void aLongJumpMatchesManySteps() {
        OvenMath.State start = new OvenMath.State(900, 0.1);
        OvenMath.State stepped = start;
        for (int i = 0; i < 300; i++) {
            stepped = OvenMath.advance(stepped, 10, 1, 1);
        }
        OvenMath.State jumped = OvenMath.advance(start, 3000, 1, 1);
        assertEquals(jumped.heat(), stepped.heat(), 1e-6);
        assertEquals(jumped.burnTicks(), stepped.burnTicks(), 1e-6);
    }

    @Test
    void configScalesFuelAndRetention() {
        OvenMath.State hot = new OvenMath.State(0, 1);
        assertTrue(OvenMath.advance(hot, 5 * HOUR, 1, 2).heat() > OvenMath.advance(hot, 5 * HOUR, 1, 1).heat());
        assertEquals(600, OvenMath.advance(new OvenMath.State(1000, 0), 200, 2, 1).burnTicks(), EPSILON);
        OvenMath.State free = OvenMath.advance(new OvenMath.State(10, 0), 5 * HOUR, 0, 1);
        assertEquals(new OvenMath.State(10, 1), free);
        assertEquals(0, OvenMath.advance(new OvenMath.State(0, 0), HOUR, 0, 1).heat(), "sem combustível não há fogo de graça");
    }

    @Test
    void warmthAndCookingFollowTheHeat() {
        assertEquals(0, OvenMath.warmth(new OvenMath.State(0, 0)));
        assertEquals(1, OvenMath.warmth(new OvenMath.State(100, 0)));
        assertEquals(1, OvenMath.warmth(new OvenMath.State(0, 0.01)));
        assertEquals(OvenMath.MAX_WARMTH, OvenMath.warmth(new OvenMath.State(0, 1)));
        assertEquals(0, OvenMath.cookingSpeed(0));
        assertEquals(0.5, OvenMath.cookingSpeed(1));
        assertEquals(1, OvenMath.cookingSpeed(OvenMath.MAX_WARMTH));
    }
}
