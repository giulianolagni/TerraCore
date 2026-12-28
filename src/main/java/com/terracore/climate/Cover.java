package com.terracore.climate;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathComputationType;
import org.jspecify.annotations.Nullable;

/** Procura um lugar coberto perto de uma criatura. Uma copa de árvore serve. */
public final class Cover {
    private static final int RANGE = 12;
    private static final int HEIGHT_RANGE = 3;
    /** Colunas sorteadas por busca, de um total de 625 ao alcance. */
    private static final int COLUMNS = 48;
    /** Traçar caminhos é caro: só as coberturas mais próximas são testadas. */
    private static final int MAX_PATHS = 3;

    private Cover() {
    }

    /** Caminho até a cobertura mais próxima entre as sorteadas, ou nulo se nenhuma pode ser alcançada. */
    public static @Nullable Path findPath(ServerLevel level, PathfinderMob mob) {
        BlockPos origin = mob.blockPosition();
        RandomSource random = mob.getRandom();
        List<BlockPos> covered = Stream.generate(() -> origin.offset(random.nextIntBetweenInclusive(-RANGE, RANGE), 0,
                        random.nextIntBetweenInclusive(-RANGE, RANGE)))
                .limit(COLUMNS)
                .map(column -> coveredGround(level, column))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingDouble(origin::distSqr))
                .limit(MAX_PATHS)
                .toList();
        for (BlockPos pos : covered) {
            @Nullable Path candidate = mob.getNavigation().createPath(pos, 0);
            if (candidate != null && candidate.canReach()) {
                return candidate;
            }
        }
        return null;
    }

    /** O chão coberto da coluna, perto da altura da criatura. */
    private static @Nullable BlockPos coveredGround(ServerLevel level, BlockPos column) {
        if (!level.isLoaded(column)) {
            return null;
        }
        for (int dy = HEIGHT_RANGE; dy >= -HEIGHT_RANGE; dy--) {
            BlockPos pos = column.above(dy);
            if (isCoveredGround(level, pos)) {
                return pos;
            }
        }
        return null;
    }

    /** Se há um teto acima e chão firme embaixo, com espaço para os pés. */
    public static boolean isCoveredGround(ServerLevel level, BlockPos pos) {
        return !Climate.isUnderOpenSky(level, pos) && canStandAt(level, pos);
    }

    private static boolean canStandAt(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isPathfindable(PathComputationType.LAND) && level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }
}
