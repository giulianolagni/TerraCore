package com.terraviva.agriculture;

import com.terraviva.climate.Climate;
import com.terraviva.config.ServerConfig;
import com.terraviva.season.Season;
import com.terraviva.season.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Geada severa do inverno, que mata as plantas a céu aberto.
 *
 * <p>É verificada no tick aleatório da terra arada, e não no da planta, porque plantas maduras não recebem ticks.
 */
public final class Frost {
    private Frost() {
    }

    public static void onFarmlandTick(ServerLevel level, BlockPos soil, RandomSource random) {
        var config = ServerConfig.INSTANCE.agriculture;
        if (!config.isEnabled() || !config.frostDamageEnabled.getAsBoolean() || !Seasons.get(level).is(Season.WINTER)) {
            return;
        }
        BlockPos plant = soil.above();
        if (threatens(level, plant, level.getBlockState(plant))
                && random.nextDouble() < FarmingMath.frostChance(Climate.localTemperature(level, plant))) {
            kill(level, plant);
        }
    }

    /**
     * Se a planta está desprotegida. Embaixo de um teto opaco não há geada. O vidro sozinho não basta, porque o calor
     * escapa pelos lados: é preciso uma estufa.
     */
    static boolean threatens(ServerLevel level, BlockPos plant, BlockState state) {
        return CropCalendar.isCrop(state) && !state.is(CropCalendar.FROST_HARDY)
                && level.canSeeSky(plant) && !Greenhouses.covers(level, plant);
    }

    private static void kill(ServerLevel level, BlockPos plant) {
        level.sendParticles(ParticleTypes.SNOWFLAKE, plant.getX() + 0.5, plant.getY() + 0.4, plant.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
        level.destroyBlock(plant, false);
        Soils.onCleared(level, plant.below());
    }
}
