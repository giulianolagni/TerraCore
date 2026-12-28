package com.terracore.ecology;

import com.terracore.climate.Climate;
import com.terracore.climate.Cover;
import com.terracore.climate.ExtremeWeather;
import com.terracore.config.ServerConfig;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import org.jspecify.annotations.Nullable;

/**
 * Durante uma tempestade ou nevasca, leva o animal para debaixo de uma cobertura próxima e o mantém ali até ela passar.
 *
 * <p>Sem cobertura ao alcance o animal segue a vida e procura de novo depois.
 */
final class SeekShelterGoal extends Goal {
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
        this.path = Cover.findPath(level, this.animal);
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
}
