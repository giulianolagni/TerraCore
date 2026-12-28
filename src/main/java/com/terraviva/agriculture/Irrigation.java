package com.terraviva.agriculture;

import com.terraviva.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;

/** Alcance da água sobre a terra arada. */
public final class Irrigation {
    private Irrigation() {
    }

    /** Distância irrigada, em blocos. Perto do limite dos chunks carregados não passa da original, para não carregar outros. */
    public static int radius(LevelReader level, BlockPos soil, int original) {
        var config = ServerConfig.INSTANCE.agriculture;
        if (!config.isEnabled()) {
            return original;
        }
        int radius = config.irrigationRadius.getAsInt();
        return radius <= original || level.isAreaLoaded(soil, radius) ? radius : original;
    }
}
