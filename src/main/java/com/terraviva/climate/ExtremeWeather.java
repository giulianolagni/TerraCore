package com.terraviva.climate;

import com.terraviva.config.ServerConfig;
import com.terraviva.season.SeasonalClimate;
import com.terraviva.season.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** Anomalia climática em vigor. Vale para todas as dimensões com estações, como a chuva do jogo. */
public final class ExtremeWeather {
    private static volatile WeatherAnomaly serverAnomaly = WeatherAnomaly.NONE;
    private static volatile WeatherAnomaly clientAnomaly = WeatherAnomaly.NONE;

    private ExtremeWeather() {
    }

    /** Anomalia na dimensão, ou {@link WeatherAnomaly#NONE} com o módulo de clima desligado. */
    public static WeatherAnomaly get(Level level) {
        WeatherAnomaly anomaly = level.isClientSide() ? clientAnomaly : serverAnomaly;
        return anomaly == WeatherAnomaly.NONE || !ServerConfig.INSTANCE.climate.isEnabled() || !Seasons.hasSeasons(level)
                ? WeatherAnomaly.NONE : anomaly;
    }

    public static void set(boolean clientSide, WeatherAnomaly anomaly) {
        if (clientSide) {
            clientAnomaly = anomaly;
        } else {
            serverAnomaly = anomaly;
        }
    }

    /** Vento neste instante, com as rajadas e o multiplicador da config, sem considerar obstáculos. */
    public static Wind wind(Level level) {
        Wind wind = get(level).wind();
        return wind.speed() == 0 ? Wind.CALM
                : wind.scaled(ServerConfig.INSTANCE.climate.windStrengthMultiplier.getAsDouble()).at(level.getGameTime());
    }

    /** Aplica a estação e a nevasca à precipitação do bioma. */
    public static Biome.Precipitation adjustPrecipitation(Level level, BlockPos pos, Biome.Precipitation original) {
        Biome.Precipitation seasonal = SeasonalClimate.adjustPrecipitation(level, pos, original);
        return seasonal == Biome.Precipitation.RAIN && get(level).snowstorm() && SeasonalClimate.isSeasonal(level.getBiome(pos))
                ? Biome.Precipitation.SNOW : seasonal;
    }
}
