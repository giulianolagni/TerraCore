package com.terracore.health;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.core.Humidity;
import com.terracore.food.Nutrition;
import com.terracore.shelter.ShelterState;
import com.terracore.thermal.BodyState;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class HydrationMathTest {
    private static final double DAY_SECONDS = 1200;

    @Test
    void aFullBarLastsMoreThanADayAtRest() {
        assertTrue(HydrationMath.MAX / HydrationMath.lossPerSecond(false, false, 20, 0, 1) > DAY_SECONDS);
    }

    @Test
    void aFullCanteenCoversADay() {
        double lost = DAY_SECONDS * HydrationMath.lossPerSecond(false, false, 20, 0, 1);
        assertTrue(CanteenItem.CAPACITY * CanteenItem.HYDRATION_PER_SIP >= lost);
    }

    @Test
    void effortHeatAndSicknessIncreaseThirst() {
        double base = HydrationMath.lossPerSecond(false, false, 20, 0, 1);
        assertEquals(base, HydrationMath.lossPerSecond(false, false, -20, 0, 1), 1e-9, "o frio não dá sede");
        assertEquals(2 * base, HydrationMath.lossPerSecond(true, false, 20, 0, 1), 1e-9);
        assertEquals(2 * base, HydrationMath.lossPerSecond(false, true, 20, 0, 1), 1e-9);
        assertTrue(HydrationMath.lossPerSecond(false, false, 36, 0, 1) > base);
        assertEquals(2 * base, HydrationMath.lossPerSecond(false, false, 90, 0, 1), 1e-9, "o calor no máximo dobra a sede");
        assertEquals(0, HydrationMath.lossPerSecond(true, true, 90, 0, 0));
        assertEquals(1.6 * base, HydrationMath.lossPerSecond(false, false, 20, 1, 1), 1e-9, "o ar seco também dá sede");
    }

    @Test
    void hydrationStaysWithinLimits() {
        assertEquals(HydrationMath.MAX, HydrationMath.add(18, 6));
        assertEquals(0, HydrationMath.add(1, -6));
    }

    @Test
    void sipsEmptyTheContainer() {
        WaterContent water = new WaterContent(2, true).afterSip();
        assertEquals(new WaterContent(1, true), water);
        assertEquals(WaterContent.EMPTY, water.afterSip());
        assertFalse(WaterContent.EMPTY.isRaw());
        assertFalse(new WaterContent(3, false).treated().isRaw());
    }

    @Test
    void payloadRoundsAndSurvivesTheNetwork() {
        VitalsPayload payload = VitalsPayload.of(-7.6, new BodyState(35.04, 0.333), new ShelterState(true, false, 0.5, 3, 1, 20), true, 0.504, 11.2F,
                new Nutrition(1.4F, 99.6F, 0, 50));
        assertEquals(new VitalsPayload(-8, 350, 33, true, false, true, 50, 12, new Nutrition(1, 100, 0, 50)), payload);
        var buffer = Unpooled.buffer();
        VitalsPayload.STREAM_CODEC.encode(buffer, payload);
        assertEquals(payload, VitalsPayload.STREAM_CODEC.decode(buffer));
        assertEquals(0, buffer.readableBytes());
    }

    @Test
    void aridAirIncreasesThirst() {
        assertEquals(1.25, HydrationMath.aridityFactor(0), 1e-9);
        assertEquals(1, HydrationMath.aridityFactor(Humidity.NEUTRAL), 1e-9);
        assertEquals(1, HydrationMath.aridityFactor(1), 1e-9);
    }
}
