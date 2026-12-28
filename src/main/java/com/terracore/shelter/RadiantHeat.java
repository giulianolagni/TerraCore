package com.terracore.shelter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jspecify.annotations.Nullable;

/** Calor direto das fontes próximas ao ar livre, que cai com a distância. */
final class RadiantHeat {
    /** Limites da soma, para que um lago de lava ou uma geleira não dominem o resto. */
    static final double MAX_WARMING = 25;
    static final double MAX_COOLING = 6;

    private RadiantHeat() {
    }

    static double at(ServerLevel level, BlockPos center) {
        double warming = 0;
        double cooling = 0;
        BlockPos min = center.offset(-ThermalBlock.MAX_RADIUS, -ThermalBlock.MAX_RADIUS, -ThermalBlock.MAX_RADIUS);
        BlockPos max = center.offset(ThermalBlock.MAX_RADIUS, ThermalBlock.MAX_RADIUS, ThermalBlock.MAX_RADIUS);
        for (SectionPos section : SectionPos.betweenClosedStream(
                SectionPos.blockToSectionCoord(min.getX()), SectionPos.blockToSectionCoord(min.getY()), SectionPos.blockToSectionCoord(min.getZ()),
                SectionPos.blockToSectionCoord(max.getX()), SectionPos.blockToSectionCoord(max.getY()), SectionPos.blockToSectionCoord(max.getZ())).toList()) {
            int reach = reach(level, section);
            if (reach == 0 || isBeyond(section, center, reach)) {
                continue;
            }
            for (BlockPos pos : BlockPos.betweenClosed(
                    Math.max(center.getX() - reach, section.minBlockX()), Math.max(center.getY() - reach, section.minBlockY()), Math.max(center.getZ() - reach, section.minBlockZ()),
                    Math.min(center.getX() + reach, section.maxBlockX()), Math.min(center.getY() + reach, section.maxBlockY()), Math.min(center.getZ() + reach, section.maxBlockZ()))) {
                @Nullable ThermalBlock block = ThermalBlock.of(level.getBlockState(pos));
                if (block != null) {
                    double heat = block.heat() * falloff(Math.sqrt(pos.distSqr(center)), block.radius());
                    warming += Math.max(heat, 0);
                    cooling += Math.min(heat, 0);
                }
            }
        }
        return Math.min(warming, MAX_WARMING) + Math.max(cooling, -MAX_COOLING);
    }

    private static boolean isBeyond(SectionPos section, BlockPos center, int reach) {
        return section.minBlockX() > center.getX() + reach || section.maxBlockX() < center.getX() - reach
                || section.minBlockY() > center.getY() + reach || section.maxBlockY() < center.getY() - reach
                || section.minBlockZ() > center.getZ() + reach || section.maxBlockZ() < center.getZ() - reach;
    }

    static double falloff(double distance, int radius) {
        return Math.clamp(1 - Math.max(distance - 1, 0) / radius, 0, 1);
    }

    /**
     * Distância a percorrer na seção, ou zero se não há fontes nela. Consulta a paleta, que tem poucos blocos distintos:
     * só as fontes de longo alcance, que são raras, exigem a busca larga.
     */
    private static int reach(ServerLevel level, SectionPos section) {
        @Nullable LevelChunk chunk = level.getChunkSource().getChunkNow(section.x(), section.z());
        if (chunk == null || section.y() < chunk.getMinSectionY() || section.y() > chunk.getMaxSectionY()) {
            return 0;
        }
        LevelChunkSection contents = chunk.getSection(chunk.getSectionIndexFromSectionY(section.y()));
        if (contents.hasOnlyAir() || !contents.maybeHas(state -> ThermalBlock.of(state) != null)) {
            return 0;
        }
        return contents.maybeHas(RadiantHeat::reachesFar) ? ThermalBlock.MAX_RADIUS : ThermalBlock.DEFAULT_RADIUS;
    }

    private static boolean reachesFar(BlockState state) {
        @Nullable ThermalBlock block = ThermalBlock.of(state);
        return block != null && block.radius() > ThermalBlock.DEFAULT_RADIUS;
    }
}
