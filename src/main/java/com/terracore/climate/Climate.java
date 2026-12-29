package com.terracore.climate;

import com.terracore.config.ServerConfig;
import com.terracore.core.HeatZones;
import com.terracore.mixin.BiomeInvoker;
import com.terracore.season.Season;
import com.terracore.season.SeasonState;
import com.terracore.season.SeasonalClimate;
import com.terracore.season.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;

/** API do clima: temperatura do ar em graus Celsius, sem considerar construções nem fontes de calor. */
public final class Climate {
    private static final double FREEZING_CELSIUS = 0;

    private Climate() {
    }

    /**
     * Temperatura do ar neste instante: bioma, altitude, estação, horário, precipitação, sol e profundidade.
     * O Nether e o End têm a temperatura constante da config. Com o módulo desligado, é a temperatura base do bioma.
     */
    public static double airTemperature(Level level, BlockPos pos) {
        var config = ServerConfig.INSTANCE.climate;
        Holder<Biome> biome = level.getBiome(pos);
        if (!config.isEnabled()) {
            return ClimateMath.toCelsius(biome.value().getBaseTemperature());
        }
        @Nullable Double constant = dimensionTemperature(level);
        if (constant != null) {
            return constant;
        }
        SeasonState season = biome.is(Tags.Biomes.IS_CAVE) ? SeasonState.INACTIVE : Seasons.get(level);
        double celsius = ClimateMath.toCelsius(SeasonalClimate.applySeason(natural(level, biome.value(), pos), season));
        if (hasOpenClimate(level, biome)) {
            boolean exposed = level.canSeeSky(pos);
            Biome.Precipitation falling = level.precipitationAt(pos);
            boolean dry = !biome.value().hasPrecipitation();
            celsius += ClimateMath.dayNightOffset(level.getOverworldClockTime(), dry)
                    + ClimateMath.weatherOffset(falling, exposed && level.isBrightOutside())
                    + ExtremeWeather.get(level).celsius();
            if (!exposed) {
                celsius = ClimateMath.underground(celsius, GroundLevel.depth(level, pos));
            }
        }
        return celsius + config.ambientTemperatureOffset.getAsDouble();
    }

    /** Temperatura do ar com o aquecimento de área das máquinas, para o que vive ou cresce no lugar. */
    public static double localTemperature(Level level, BlockPos pos) {
        return HeatZones.warm(level, pos, airTemperature(level, pos));
    }

    /**
     * Temperatura da água corrente: bioma, altitude, estação, anomalias e aquecimento de área. Ela não acompanha a hora do
     * dia, então o que congela no inverno continua congelado ao meio-dia.
     */
    public static double waterTemperature(Level level, BlockPos pos) {
        var config = ServerConfig.INSTANCE.climate;
        Holder<Biome> biome = level.getBiome(pos);
        @Nullable Double constant = dimensionTemperature(level);
        double celsius;
        if (!config.isEnabled()) {
            celsius = ClimateMath.toCelsius(biome.value().getBaseTemperature());
        } else if (constant != null) {
            celsius = constant;
        } else {
            boolean open = hasOpenClimate(level, biome);
            SeasonState season = open ? Seasons.get(level) : SeasonState.INACTIVE;
            celsius = ClimateMath.toCelsius(SeasonalClimate.applySeason(natural(level, biome.value(), pos), season));
            if (open) {
                celsius += ExtremeWeather.get(level).celsius();
                if (!level.canSeeSky(pos)) {
                    celsius = ClimateMath.underground(celsius, GroundLevel.depth(level, pos));
                }
            }
            celsius += config.ambientTemperatureOffset.getAsDouble();
        }
        return HeatZones.warm(level, pos, celsius);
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
        @Nullable Double constant = dimensionTemperature(level);
        if (constant != null) {
            return constant;
        }
        double celsius = ClimateMath.toCelsius(natural(level, biome.value(), pos));
        if (hasOpenClimate(level, biome) && !level.canSeeSky(pos)) {
            celsius = ClimateMath.underground(celsius, GroundLevel.depth(level, pos));
        }
        return celsius + config.ambientTemperatureOffset.getAsDouble();
    }

    /** Secura do ar neste lugar durante uma onda de calor. Zero no clima normal e, aos poucos, embaixo da terra. */
    public static double dryness(Level level, BlockPos pos) {
        double dryness = ExtremeWeather.get(level).dryness();
        if (dryness == 0 || !hasOpenClimate(level, level.getBiome(pos))) {
            return 0;
        }
        return level.canSeeSky(pos) ? dryness : dryness * (1 - ClimateMath.undergroundFraction(GroundLevel.depth(level, pos)));
    }

    /** Se o inverno está rigoroso no lugar: o ar no ponto de congelamento, ou uma nevasca em qualquer época. */
    public static boolean isHarshWinter(Level level, BlockPos pos) {
        return ExtremeWeather.get(level).snowstorm() || Seasons.get(level).is(Season.WINTER) && airTemperature(level, pos) <= FREEZING_CELSIUS;
    }

    /** Se não há bloco algum acima. Diferente da luz do céu, um teto de vidro também conta como abrigo. */
    public static boolean isUnderOpenSky(LevelReader level, BlockPos pos) {
        return pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
    }

    /** Temperatura constante de uma dimensão de clima extremo, ou nulo nas demais e com a opção dela desligada. */
    private static @Nullable Double dimensionTemperature(Level level) {
        var config = ServerConfig.INSTANCE.climate;
        double offset = config.ambientTemperatureOffset.getAsDouble();
        if (level.dimension() == Level.NETHER && config.netherClimateEnabled.getAsBoolean()) {
            return config.netherTemperature.getAsDouble() + offset;
        }
        if (level.dimension() == Level.END && config.endClimateEnabled.getAsBoolean()) {
            return config.endTemperature.getAsDouble() + offset;
        }
        return null;
    }

    /** Cavernas com bioma próprio, como as de gelo, têm temperatura constante. O Nether e o End também. */
    private static boolean hasOpenClimate(Level level, Holder<Biome> biome) {
        return level.canHaveWeather() && !biome.is(Tags.Biomes.IS_CAVE);
    }

    /** Temperatura natural na escala do Minecraft, com o resfriamento por altitude ajustado pela config. */
    private static float natural(Level level, Biome biome, BlockPos pos) {
        BiomeInvoker invoker = (BiomeInvoker) (Object) biome;
        int seaLevel = level.getSeaLevel();
        float here = invoker.terracore$getTemperature(pos, seaLevel);
        if (pos.getY() <= seaLevel) {
            return here;
        }
        float atSeaLevel = invoker.terracore$getTemperature(pos.atY(seaLevel), seaLevel);
        float multiplier = (float) ServerConfig.INSTANCE.climate.altitudeCoolingMultiplier.getAsDouble();
        return atSeaLevel - (atSeaLevel - here) * multiplier;
    }
}
