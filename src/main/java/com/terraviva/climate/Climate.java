package com.terraviva.climate;

import com.terraviva.config.ServerConfig;
import com.terraviva.mixin.BiomeInvoker;
import com.terraviva.season.SeasonState;
import com.terraviva.season.SeasonalClimate;
import com.terraviva.season.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.Tags;

/** API do clima: temperatura do ar em graus Celsius, sem considerar construções nem fontes de calor. */
public final class Climate {
    private Climate() {
    }

    /**
     * Temperatura do ar neste instante: bioma, altitude, estação, horário, precipitação, sol e profundidade.
     * Com o módulo desligado, é a temperatura base do bioma.
     */
    public static double airTemperature(Level level, BlockPos pos) {
        var config = ServerConfig.INSTANCE.climate;
        Holder<Biome> biome = level.getBiome(pos);
        if (!config.isEnabled()) {
            return ClimateMath.toCelsius(biome.value().getBaseTemperature());
        }
        SeasonState season = biome.is(Tags.Biomes.IS_CAVE) ? SeasonState.INACTIVE : Seasons.get(level);
        double celsius = ClimateMath.toCelsius(SeasonalClimate.applySeason(natural(level, biome.value(), pos), season));
        if (hasOpenClimate(level, biome)) {
            boolean exposed = level.canSeeSky(pos);
            Biome.Precipitation falling = level.precipitationAt(pos);
            boolean dry = !biome.value().hasPrecipitation();
            celsius += ClimateMath.dayNightOffset(level.getOverworldClockTime(), dry)
                    + ClimateMath.weatherOffset(falling, exposed && level.isBrightOutside());
            if (!exposed) {
                celsius = ClimateMath.underground(celsius, GroundLevel.depth(level, pos));
            }
        }
        return celsius + config.ambientTemperatureOffset.getAsDouble();
    }

    /**
     * Temperatura típica do lugar, sem estação, horário nem clima. Quase não muda, e por isso serve de base para o que
     * é calculado raramente, como a conservação dos alimentos em um baú.
     */
    public static double typicalTemperature(Level level, BlockPos pos) {
        var config = ServerConfig.INSTANCE.climate;
        Holder<Biome> biome = level.getBiome(pos);
        if (!config.isEnabled()) {
            return ClimateMath.toCelsius(biome.value().getBaseTemperature());
        }
        double celsius = ClimateMath.toCelsius(natural(level, biome.value(), pos));
        if (hasOpenClimate(level, biome) && !level.canSeeSky(pos)) {
            celsius = ClimateMath.underground(celsius, GroundLevel.depth(level, pos));
        }
        return celsius + config.ambientTemperatureOffset.getAsDouble();
    }

    /** Cavernas com bioma próprio, como as de gelo, têm temperatura constante. O Nether e o End também. */
    private static boolean hasOpenClimate(Level level, Holder<Biome> biome) {
        return level.canHaveWeather() && !biome.is(Tags.Biomes.IS_CAVE);
    }

    /** Temperatura natural na escala do Minecraft, com o resfriamento por altitude ajustado pela config. */
    private static float natural(Level level, Biome biome, BlockPos pos) {
        BiomeInvoker invoker = (BiomeInvoker) (Object) biome;
        int seaLevel = level.getSeaLevel();
        float here = invoker.terraviva$getTemperature(pos, seaLevel);
        if (pos.getY() <= seaLevel) {
            return here;
        }
        float atSeaLevel = invoker.terraviva$getTemperature(pos.atY(seaLevel), seaLevel);
        float multiplier = (float) ServerConfig.INSTANCE.climate.altitudeCoolingMultiplier.getAsDouble();
        return atSeaLevel - (atSeaLevel - here) * multiplier;
    }
}
