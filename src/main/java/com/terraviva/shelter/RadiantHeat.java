package com.terraviva.shelter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jspecify.annotations.Nullable;

/** Calor direto das fontes próximas ao ar livre, que cai com a distância. */
final class RadiantHeat {
    static final int RADIUS = 5;
    /** Limites da soma, para que um lago de lava ou uma geleira não dominem o resto. */
    static final double MAX_WARMING = 25;
    static final double MAX_COOLING = 6;

    private RadiantHeat() {
    }

    static double at(ServerLevel level, BlockPos center) {
        double warming = 0;
        double cooling = 0;
        BlockPos min = center.offset(-RADIUS, -RADIUS, -RADIUS);
        BlockPos max = center.offset(RADIUS, RADIUS, RADIUS);
        for (SectionPos section : SectionPos.betweenClosedStream(
                SectionPos.blockToSectionCoord(min.getX()), SectionPos.blockToSectionCoord(min.getY()), SectionPos.blockToSectionCoord(min.getZ()),
                SectionPos.blockToSectionCoord(max.getX()), SectionPos.blockToSectionCoord(max.getY()), SectionPos.blockToSectionCoord(max.getZ())).toList()) {
            if (!mayHaveSources(level, section)) {
                continue;
            }
            for (BlockPos pos : BlockPos.betweenClosed(
                    Math.max(min.getX(), section.minBlockX()), Math.max(min.getY(), section.minBlockY()), Math.max(min.getZ(), section.minBlockZ()),
                    Math.min(max.getX(), section.maxBlockX()), Math.min(max.getY(), section.maxBlockY()), Math.min(max.getZ(), section.maxBlockZ()))) {
                @Nullable ThermalBlock block = ThermalBlock.of(level.getBlockState(pos));
                if (block != null) {
                    double heat = block.heat() * falloff(Math.sqrt(pos.distSqr(center)));
                    warming += Math.max(heat, 0);
                    cooling += Math.min(heat, 0);
                }
            }
        }
        return Math.min(warming, MAX_WARMING) + Math.max(cooling, -MAX_COOLING);
    }

    static double falloff(double distance) {
        return Math.clamp(1 - Math.max(distance - 1, 0) / RADIUS, 0, 1);
    }

    /** Consulta a paleta da seção, que tem poucos blocos distintos, antes de percorrê-la. */
    private static boolean mayHaveSources(ServerLevel level, SectionPos section) {
        @Nullable LevelChunk chunk = level.getChunkSource().getChunkNow(section.x(), section.z());
        if (chunk == null || section.y() < chunk.getMinSectionY() || section.y() > chunk.getMaxSectionY()) {
            return false;
        }
        LevelChunkSection contents = chunk.getSection(chunk.getSectionIndexFromSectionY(section.y()));
        return !contents.hasOnlyAir() && contents.maybeHas(RadiantHeat::isSource);
    }

    private static boolean isSource(BlockState state) {
        return ThermalBlock.of(state) != null;
    }
}
