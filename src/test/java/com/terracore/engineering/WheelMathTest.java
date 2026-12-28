package com.terracore.engineering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WheelMathTest {
    @Test
    void freezingHasSlack() {
        assertFalse(WheelMath.isFrozen(false, 0));
        assertTrue(WheelMath.isFrozen(false, -0.1));
        assertTrue(WheelMath.isFrozen(true, 1.9));
        assertFalse(WheelMath.isFrozen(true, 2));
    }

    @Test
    void strengthFollowsTheStreamsAndIceStopsEverything() {
        assertEquals(0, WheelMath.signal(WheelMath.flow(0), false));
        assertEquals(5, WheelMath.signal(WheelMath.flow(1), false));
        assertEquals(15, WheelMath.signal(WheelMath.flow(5), false));
        assertEquals(150, WheelMath.pumped(WheelMath.flow(3), false));
        assertEquals(0, WheelMath.signal(3, true));
        assertEquals(0, WheelMath.pumped(3, true));
    }

    /** Uma correnteza basta para repor a água que uma caldeira a todo fogo evapora. */
    @Test
    void oneStreamFeedsABoiler() {
        assertTrue(WheelMath.pumped(1, false) >= HeatMath.BOILER_OUTPUT_PER_TICK * 20 / HeatMath.HEAT_PER_WATER);
    }
}
