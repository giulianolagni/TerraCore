package com.terraviva.agriculture;

import com.terraviva.climate.Climate;
import com.terraviva.climate.ExtremeWeather;
import com.terraviva.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Alcance da água sobre a terra arada e o ressecamento dela em uma seca. */
public final class Irrigation {
    private static final int EXTRA_DRYING = 2;

    private Irrigation() {
    }

    /** Distância irrigada, em blocos. Perto do limite dos chunks carregados não passa da original, para não carregar outros. */
    public static int radius(LevelReader level, BlockPos soil, int original) {
        var config = ServerConfig.INSTANCE.agriculture;
        if (!config.isEnabled()) {
            return original;
        }
        int radius = droughtRadius(config.irrigationRadius.getAsInt(), level instanceof Level world ? drought(world, soil) : 0);
        return radius <= original || level.isAreaLoaded(soil, radius) ? radius : original;
    }

    /** Uma seca corta o alcance pela metade, mas a água ao lado sempre molha. */
    static int droughtRadius(int radius, double drought) {
        return radius == 0 ? 0 : Math.max(1, (int) Math.round(radius * (1 - 0.5 * Math.min(1, drought))));
    }

    /** Resseca a terra exposta que nenhuma água alcança, além da atualização normal do jogo. */
    public static void dryOut(ServerLevel level, BlockPos soil, RandomSource random) {
        BlockState state = level.getBlockState(soil);
        if (!(state.getBlock() instanceof FarmlandBlock) || !ServerConfig.INSTANCE.agriculture.isEnabled()) {
            return;
        }
        int moisture = state.getValue(FarmlandBlock.MOISTURE);
        // A terra que acabou de ser molhada volta ao máximo; abaixo dele, ela já está secando.
        if (moisture > 0 && moisture < FarmlandBlock.MAX_MOISTURE && random.nextDouble() < drought(level, soil)) {
            level.setBlock(soil, state.setValue(FarmlandBlock.MOISTURE, Math.max(0, moisture - EXTRA_DRYING)), Block.UPDATE_CLIENTS);
        }
    }

    /** Secura que atinge o solo. Uma estufa ou qualquer teto protege. */
    private static double drought(Level level, BlockPos soil) {
        double dryness = ExtremeWeather.get(level).dryness();
        return dryness > 0 && Climate.isUnderOpenSky(level, soil.above()) ? dryness : 0;
    }
}
