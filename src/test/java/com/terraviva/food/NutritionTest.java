package com.terraviva.food;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NutritionTest {
    private static final double DAY_SECONDS = 1200;

    @Test
    void mealsFillOnlyTheirGroups() {
        Nutrition fed = Nutrition.EMPTY.afterMeal(List.of(NutritionGroup.PROTEIN, NutritionGroup.VEGETABLE), 8, 1);
        assertEquals(new Nutrition(40, 40, 0, 0), fed);
        assertEquals(new Nutrition(20, 20, 0, 0), Nutrition.EMPTY.afterMeal(List.of(NutritionGroup.PROTEIN, NutritionGroup.VEGETABLE), 8, 0.5));
        assertEquals(Nutrition.EMPTY, Nutrition.EMPTY.afterMeal(List.of(), 8, 1));
    }

    @Test
    void reservesStayWithinLimits() {
        Nutrition full = new Nutrition(90, 90, 90, 90).afterMeal(List.of(NutritionGroup.values()), 20, 5);
        assertEquals(new Nutrition(100, 100, 100, 100), full);
        assertEquals(Nutrition.EMPTY, full.afterTime(100 * DAY_SECONDS));
    }

    @Test
    void reservesDecaySlowly() {
        assertEquals(80, new Nutrition(100, 0, 0, 0).afterTime(DAY_SECONDS).protein(), 1e-3);
        Nutrition ticking = new Nutrition(100, 0, 0, 0);
        for (int second = 0; second < DAY_SECONDS; second++) {
            ticking = ticking.afterTime(1);
        }
        assertEquals(80, ticking.protein(), 0.05);
    }

    @ParameterizedTest
    @CsvSource({"0, 0, 0, 0, 0", "100, 0, 0, 0, 0", "30, 30, 0, 0, 1", "30, 29.9, 0, 0, 0", "50, 50, 50, 0, 2", "30, 30, 30, 30, 3"})
    void varietyRaisesTheTier(float protein, float vegetable, float grain, float fruit, int tier) {
        assertEquals(tier, new Nutrition(protein, vegetable, grain, fruit).tier());
    }

    @Test
    void eachTierKeepsThePreviousBonuses() {
        assertEquals(0, Nutrition.thermalTolerance(1));
        assertTrue(Nutrition.thermalTolerance(2) > 0);
        assertEquals(Nutrition.thermalTolerance(2), Nutrition.thermalTolerance(3));
        assertFalse(Nutrition.regenerates(2));
        assertTrue(Nutrition.regenerates(3));
    }

    @Test
    void nutritionSurvivesSaving() {
        Nutrition nutrition = new Nutrition(12.5F, 0, 99, 30);
        var tag = Nutrition.CODEC.codec().encodeStart(NbtOps.INSTANCE, nutrition).getOrThrow();
        assertEquals(nutrition, Nutrition.CODEC.codec().parse(NbtOps.INSTANCE, tag).getOrThrow());
    }
}
