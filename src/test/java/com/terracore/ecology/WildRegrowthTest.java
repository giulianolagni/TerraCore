package com.terracore.ecology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.IntStream;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.junit.jupiter.api.Test;

/** Escolha dos chunks em que as plantas silvestres brotam. */
class WildRegrowthTest {
    private static final int SIDE = 200;

    private static double fertileFraction(long seed, DeferredBlock<SeasonalPlantBlock> plant, double multiplier) {
        long fertile = IntStream.range(0, SIDE * SIDE)
                .filter(i -> WildRegrowth.isFertile(seed, new ChunkPos(i % SIDE - SIDE / 2, i / SIDE - SIDE / 2), plant, multiplier)).count();
        return (double) fertile / (SIDE * SIDE);
    }

    @Test
    void densityMatchesWorldGeneration() {
        for (var plant : FloraContent.plants()) {
            double expected = 1.0 / FloraContent.rarityOf(plant);
            for (long seed : new long[] {0, 1, -8230514, 1L << 40}) {
                assertEquals(expected, fertileFraction(seed, plant, 1), expected * 0.15, plant.getId() + " com a semente " + seed);
            }
            assertEquals(3 * expected, fertileFraction(7, plant, 3), expected * 0.4, plant.getId().toString());
            assertEquals(0, fertileFraction(7, plant, 0));
            assertEquals(1, fertileFraction(7, plant, 50), "o máximo da config vale para todos os chunks");
        }
    }

    @Test
    void plantsDoNotShareTheSameChunks() {
        long both = IntStream.range(0, SIDE * SIDE).mapToObj(i -> new ChunkPos(i % SIDE, i / SIDE))
                .filter(pos -> WildRegrowth.isFertile(3, pos, FloraContent.MEDICINAL_HERB, 1) && WildRegrowth.isFertile(3, pos, FloraContent.WILD_RASPBERRY, 1))
                .count();
        assertEquals(SIDE * SIDE / (12.0 * 16), both, 60);
    }
}
