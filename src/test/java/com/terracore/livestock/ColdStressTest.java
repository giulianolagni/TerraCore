package com.terracore.livestock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class ColdStressTest {
    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false", "true,true"})
    void mildWeatherAlwaysCures(boolean sheltered, boolean fed) {
        assertFalse(ColdStress.next(true, false, sheltered, fed));
        assertFalse(ColdStress.next(false, false, sheltered, fed));
    }

    @Test
    void foodAloneDoesNotReplaceTheBarn() {
        assertTrue(ColdStress.next(false, true, false, false));
        assertTrue(ColdStress.next(false, true, false, true));
        assertTrue(ColdStress.next(true, true, false, true));
    }

    @Test
    void theBarnPreventsStressButOnlyFoodCuresIt() {
        assertFalse(ColdStress.next(false, true, true, false));
        assertTrue(ColdStress.next(true, true, true, false));
        assertFalse(ColdStress.next(true, true, true, true));
    }

    @Test
    void consumptionShortensEachMeal() {
        assertEquals(24000, ColdStress.mealTicks(1));
        assertEquals(12000, ColdStress.mealTicks(2));
        assertEquals(48000, ColdStress.mealTicks(0.5));
        assertEquals(24000, ColdStress.mealTicks(0));
    }

    @Test
    void theTroughOnlyLooksEmptyOrFullWhenItIs() {
        assertEquals(0, HayTroughBlock.fillStage(0));
        assertEquals(1, HayTroughBlock.fillStage(1));
        assertEquals(1, HayTroughBlock.fillStage(6));
        assertEquals(2, HayTroughBlock.fillStage(7));
        assertEquals(3, HayTroughBlock.fillStage(13));
        assertEquals(3, HayTroughBlock.fillStage(HayTroughBlock.CAPACITY));
    }
}
