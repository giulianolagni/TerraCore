package com.terraviva.climate;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/** Estima a altura do terreno em volta de uma posição, sem se deixar enganar pelo telhado de uma casa. */
public final class GroundLevel {
    private static final int RADIUS = 12;
    private static final int[][] SAMPLES = {
            {RADIUS, 0}, {-RADIUS, 0}, {0, RADIUS}, {0, -RADIUS},
            {RADIUS, RADIUS}, {RADIUS, -RADIUS}, {-RADIUS, RADIUS}, {-RADIUS, -RADIUS}};

    private GroundLevel() {
    }

    /**
     * Quantos blocos a posição está abaixo do terreno vizinho; zero ou negativo na superfície. Usa a mediana de oito
     * pontos ao redor, só nos chunks já carregados.
     */
    public static int depth(Level level, BlockPos pos) {
        int[] heights = new int[SAMPLES.length];
        int count = 0;
        for (int[] sample : SAMPLES) {
            int x = pos.getX() + sample[0];
            int z = pos.getZ() + sample[1];
            @Nullable LevelChunk chunk = level.getChunkSource()
                    .getChunkNow(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
            if (chunk != null) {
                heights[count++] = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
            }
        }
        return count == 0 ? 0 : median(Arrays.copyOf(heights, count)) - pos.getY();
    }

    static int median(int[] values) {
        int[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted[(sorted.length - 1) / 2];
    }
}
