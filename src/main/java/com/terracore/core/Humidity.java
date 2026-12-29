package com.terracore.core;

import com.terracore.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * Umidade do ar, de 0 (seco) a 1 (saturado). Vem do bioma e da chuva e é escalada pela config do clima.
 *
 * <p>Fica em {@code core} porque a superfície ({@code season}) também a consulta, e {@code climate} depende dela.
 */
public final class Humidity {
    /** Umidade da planície, que não muda nada. Também é o valor de todo lugar com o módulo de clima desligado. É um float, como no bioma. */
    public static final double NEUTRAL = 0.4F;

    private static final double RAIN = 0.3;
    private static final double DRY_AIR_DRYING = 0.5;
    private static final double HUMID_AIR_DRYING = 0.6;

    private Humidity() {
    }

    /** Umidade neste instante. */
    public static double of(Level level, BlockPos pos) {
        Biome biome = level.getBiome(pos).value();
        return scaled(biome.getModifiedClimateSettings().downfall() + (level.isRaining() && biome.hasPrecipitation() ? RAIN : 0));
    }

    /** Umidade típica do lugar, sem a chuva. Serve de base para o que é calculado raramente, como um baú. */
    public static double typical(Level level, BlockPos pos) {
        return scaled(level.getBiome(pos).value().getModifiedClimateSettings().downfall());
    }

    /** Umidade média do mundo, para o que não depende do lugar. Só a config a afasta de {@link #NEUTRAL}. */
    public static double average() {
        return scaled(NEUTRAL);
    }

    private static double scaled(double natural) {
        var config = ServerConfig.INSTANCE.climate;
        return config.isEnabled() ? Math.clamp(natural * config.humidityMultiplier.getAsDouble(), 0, 1) : NEUTRAL;
    }

    /** Distância até {@link #NEUTRAL}: de -1, no ar seco, a 1, no saturado. */
    public static double deviation(double humidity) {
        return humidity < NEUTRAL ? humidity / NEUTRAL - 1 : (humidity - NEUTRAL) / (1 - NEUTRAL);
    }

    /** Velocidade com que a água exposta evapora: 1,5 no ar seco, 1 na planície e 0,4 no ar saturado. */
    public static double dryingFactor(double humidity) {
        double deviation = deviation(humidity);
        return 1 - deviation * (deviation < 0 ? DRY_AIR_DRYING : HUMID_AIR_DRYING);
    }
}
