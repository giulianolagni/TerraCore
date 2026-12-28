package com.terraviva.ecology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.terraviva.config.section.EcologyConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Pressão de caça, recuperação na primavera e o que fica salvo com o mundo. */
class WildlifeTest {
    private static final double EPSILON = 1e-9;
    private static final double MID_SUMMER = 1.375;
    private static final double MID_WINTER = 1.875;
    private static final double NEXT_SPRING = 2;
    private static final double NEXT_SUMMER = 2.25;

    @ParameterizedTest
    @CsvSource({"0, 1", "4, 1", "10, 0.5", "16, 0", "99, 0"})
    void spawnsDropOnlyPastTheSustainableHunt(double pressure, double factor) {
        assertEquals(factor, WildlifeMath.spawnFactor(pressure), EPSILON);
    }

    @Test
    void killsAccumulateUpToTheLimitAndScaleWithThePopulation() {
        double pressure = 0;
        for (int kill = 0; kill < 40; kill++) {
            pressure = WildlifeMath.afterKill(pressure, 1);
        }
        assertEquals(WildlifeMath.MAX_PRESSURE, pressure, EPSILON);
        assertEquals(0.5, WildlifeMath.afterKill(0, 2), EPSILON, "o dobro de animais sente metade de cada abate");
    }

    @Test
    void everyPredationMultiplierChangesHowOftenWolvesAct() {
        assertEquals(0, WildlifeMath.actionChance(0), EPSILON);
        double last = 0;
        for (double multiplier = 0.5; multiplier <= EcologyConfig.MAX_PREDATION; multiplier += 0.5) {
            double chance = WildlifeMath.actionChance(multiplier);
            assertTrue(chance > last, "o multiplicador " + multiplier + " não muda nada");
            last = chance;
        }
        assertEquals(1, last, EPSILON);
    }

    @Test
    void regionsAreEightChunksWideOnBothSidesOfTheOrigin() {
        assertEquals(0, WildlifeMath.region(7));
        assertEquals(1, WildlifeMath.region(8));
        assertEquals(-1, WildlifeMath.region(-1));
        assertEquals(-1, WildlifeMath.region(-8));
        assertEquals(-2, WildlifeMath.region(-9));
    }

    @Test
    void onlySpringRecovers() {
        assertEquals(0, WildlifeMath.recovery(MID_SUMMER, MID_WINTER, true, 1), EPSILON);
        assertEquals(0, WildlifeMath.recovery(MID_SUMMER, NEXT_SPRING, true, 1), EPSILON);
        assertEquals(WildlifeMath.MAX_PRESSURE / 2, WildlifeMath.recovery(MID_SUMMER, 2.125, true, 1), EPSILON, "meia primavera");
        assertEquals(WildlifeMath.MAX_PRESSURE, WildlifeMath.recovery(MID_SUMMER, NEXT_SUMMER, true, 1), EPSILON);
        assertEquals(WildlifeMath.MAX_PRESSURE * 2, WildlifeMath.recovery(MID_SUMMER, NEXT_SUMMER, true, 2), EPSILON);
        assertEquals(0, WildlifeMath.recovery(MID_SUMMER, NEXT_SUMMER, true, 0), EPSILON);
    }

    @Test
    void withoutSeasonsRecoveryTakesTheWholeYear() {
        assertEquals(WildlifeMath.MAX_PRESSURE / 2, WildlifeMath.recovery(1.25, 1.75, false, 1), EPSILON);
    }

    @Test
    void movingTheCalendarBackChangesNothing() {
        assertEquals(0, WildlifeMath.recovery(NEXT_SUMMER, MID_SUMMER, true, 1), EPSILON);
        assertEquals(0, WildlifeMath.recovery(NEXT_SUMMER, MID_SUMMER, false, 1), EPSILON);
    }

    @Test
    void pressureStaysInItsRegionUntilSpring() {
        WildlifeData data = new WildlifeData();
        data.advanceTo(MID_SUMMER, true, 1);
        data.setPressureAt(3, 3, 12);
        assertEquals(12, data.pressureAt(7, 0), EPSILON, "mesma região");
        assertEquals(0, data.pressureAt(8, 3), EPSILON, "região vizinha");
        data.advanceTo(MID_WINTER, true, 1);
        assertEquals(12, data.pressureAt(3, 3), EPSILON);
        data.advanceTo(2.125, true, 1);
        assertEquals(4, data.pressureAt(3, 3), EPSILON);
        data.advanceTo(NEXT_SUMMER, true, 1);
        assertEquals(0, data.pressureAt(3, 3), EPSILON);
    }

    @Test
    void savedDataSurvivesARoundTrip() {
        WildlifeData data = new WildlifeData();
        data.advanceTo(MID_SUMMER, true, 1);
        data.setPressureAt(-20, 5, 9.5);
        data.setPressureAt(40, -70, 2);
        assertTrue(data.isDirty());
        JsonElement json = WildlifeData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        WildlifeData loaded = WildlifeData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(9.5, loaded.pressureAt(-20, 5), EPSILON);
        assertEquals(2, loaded.pressureAt(40, -70), EPSILON);
        // A primavera que passou com o mundo fechado também conta.
        loaded.advanceTo(NEXT_SUMMER, true, 1);
        assertEquals(0, loaded.pressureAt(-20, 5), EPSILON);
    }
}
