package com.terraviva.agriculture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import org.junit.jupiter.api.Test;

class SoilPlotTest {
    private static final long DAY = FarmingMath.TICKS_PER_DAY;
    private static final ResourceKey<Block> WHEAT = crop("wheat");
    private static final ResourceKey<Block> CARROTS = crop("carrots");

    private static ResourceKey<Block> crop(String name) {
        return ResourceKey.create(Registries.BLOCK, Identifier.withDefaultNamespace(name));
    }

    @Test
    void onlyChangingCropsCountsAsRotation() {
        SoilPlot once = SoilPlot.NATURAL.harvested(WHEAT, 6, 1);
        assertEquals(44, once.fertility());
        assertEquals(38, once.harvested(WHEAT, 6, 1).fertility());
        assertEquals(47, once.harvested(CARROTS, 6, 1).fertility());
    }

    @Test
    void soilRestsOnlyWhileEmpty() {
        SoilPlot planted = new SoilPlot(20, Optional.of(WHEAT), SoilPlot.PLANTED);
        assertEquals(planted, planted.at(100 * DAY, 1));

        SoilPlot resting = planted.restingFrom(DAY);
        assertEquals(30, resting.at(2 * DAY, 1).fertility());
        assertEquals(30, resting.at(2 * DAY, 1).planted().at(9 * DAY, 1).fertility());
        assertEquals(resting, resting.restingFrom(5 * DAY), "o descanso recomeçou");
    }

    @Test
    void readingOftenDoesNotChangeTheResult() {
        SoilPlot resting = new SoilPlot(10, Optional.of(WHEAT), 0);
        SoilPlot stepped = resting;
        for (long now = 0; now <= 2 * DAY; now += 1000) {
            stepped = stepped.at(now, 1);
        }
        assertEquals(resting.at(2 * DAY, 1).fertility(), stepped.fertility(), 0.01F);
    }

    @Test
    void restedSoilForgetsTheLastCropAndTakesNoSpace() {
        SoilPlot resting = new SoilPlot(45, Optional.of(WHEAT), 0);
        assertFalse(resting.at(DAY / 2 + 1, 1).isNatural(), "esqueceu a cultura cedo demais");
        assertTrue(resting.at(DAY, 1).isNatural());
        assertFalse(new SoilPlot(80, Optional.empty(), 0).at(50 * DAY, 1).isNatural(), "a adubação se perdeu");
    }

    @Test
    void compostStopsAtTheMaximum() {
        assertEquals(75, SoilPlot.NATURAL.enriched(CompostItem.FERTILITY).fertility());
        assertEquals(100, new SoilPlot(90, Optional.empty(), 0).enriched(CompostItem.FERTILITY).fertility());
    }

    @Test
    void chunkSoilSurvivesSaving() {
        ChunkSoil soil = new ChunkSoil(Map.of(
                new BlockPos(-3, 64, 9), new SoilPlot(12.5F, Optional.of(WHEAT), 777),
                new BlockPos(0, -10, 0), new SoilPlot(80, Optional.empty(), SoilPlot.PLANTED)));
        var codec = ChunkSoil.codec().codec();
        var saved = codec.encodeStart(JsonOps.INSTANCE, soil).getOrThrow();
        assertEquals(soil, codec.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }
}
