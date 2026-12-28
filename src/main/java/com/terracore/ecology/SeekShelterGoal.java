package com.terracore.ecology;

import com.terracore.climate.Climate;
import com.terracore.climate.ExtremeWeather;
import com.terracore.config.ServerConfig;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathComputationType;
import org.jspecify.annotations.Nullable;

/**
 * Durante uma tempestade ou nevasca, leva o animal para debaixo de uma cobertura próxima e o mantém ali até ela passar.
 *
 * <p>Uma copa de árvore serve. Sem cobertura ao alcance o animal segue a vida e procura de novo depois.
 */
final class SeekShelterGoal extends Goal {
    private static final int RANGE = 12;
    private static final int HEIGHT_RANGE = 3;
    /** Colunas sorteadas por busca, de um total de 625 ao alcance. */
    private static final int COLUMNS = 48;
    /** Traçar caminhos é caro: só as coberturas mais próximas são testadas. */
    private static final int MAX_PATHS = 3;
    private static final int RETRY_TICKS = 100;
    private static final double SPEED = 1.25;

    private final PathfinderMob animal;
    private long nextSearch;
    private @Nullable Path path;

    SeekShelterGoal(PathfinderMob animal) {
        this.animal = animal;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        ServerLevel level = getServerLevel(this.animal);
        long now = level.getGameTime();
        if (now < this.nextSearch || !this.shouldHide(level)) {
            return false;
        }
        this.path = null;
        if (!this.isExposed(level)) {
            return true;
        }
        this.nextSearch = now + RETRY_TICKS + this.animal.getRandom().nextInt(RETRY_TICKS);
        this.path = this.findShelter(level);
        return this.path != null;
    }

    @Override
    public boolean canContinueToUse() {
        ServerLevel level = getServerLevel(this.animal);
        return this.shouldHide(level) && (!this.animal.getNavigation().isDone() || !this.isExposed(level));
    }

    @Override
    public void start() {
        if (this.path != null) {
            this.animal.getNavigation().moveTo(this.path, SPEED);
        } else {
            this.animal.getNavigation().stop();
        }
    }

    @Override
    public void stop() {
        this.animal.getNavigation().stop();
        this.path = null;
    }

    private boolean shouldHide(ServerLevel level) {
        var config = ServerConfig.INSTANCE.ecology;
        return (level.isThundering() || ExtremeWeather.get(level).snowstorm())
                && config.isEnabled() && config.stormShelterEnabled.getAsBoolean()
                && !this.animal.isLeashed() && !this.animal.isVehicle() && !this.animal.isPassenger()
                && level.getBiome(this.animal.blockPosition()).value().hasPrecipitation();
    }

    private boolean isExposed(ServerLevel level) {
        return Climate.isUnderOpenSky(level, this.animal.blockPosition());
    }

    private @Nullable Path findShelter(ServerLevel level) {
        BlockPos origin = this.animal.blockPosition();
        RandomSource random = this.animal.getRandom();
        List<BlockPos> covered = Stream.generate(() -> origin.offset(random.nextIntBetweenInclusive(-RANGE, RANGE), 0,
                        random.nextIntBetweenInclusive(-RANGE, RANGE)))
                .limit(COLUMNS)
                .map(column -> coveredGround(level, column))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingDouble(origin::distSqr))
                .limit(MAX_PATHS)
                .toList();
        for (BlockPos pos : covered) {
            @Nullable Path candidate = this.animal.getNavigation().createPath(pos, 0);
            if (candidate != null && candidate.canReach()) {
                return candidate;
            }
        }
        return null;
    }

    /** O chão coberto da coluna, perto da altura do animal. */
    private static @Nullable BlockPos coveredGround(ServerLevel level, BlockPos column) {
        if (!level.isLoaded(column)) {
            return null;
        }
        for (int dy = HEIGHT_RANGE; dy >= -HEIGHT_RANGE; dy--) {
            BlockPos pos = column.above(dy);
            if (!Climate.isUnderOpenSky(level, pos) && canStandAt(level, pos)) {
                return pos;
            }
        }
        return null;
    }

    private static boolean canStandAt(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isPathfindable(PathComputationType.LAND) && level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }
}
