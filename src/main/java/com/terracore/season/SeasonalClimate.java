package com.terracore.season;

import com.terracore.mixin.BiomeInvoker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.Tags;

/**
 * Efeito da estação sobre a temperatura e a precipitação.
 *
 * <p>O bioma nunca é alterado: a geração de mundo consulta a temperatura dele, e chunks criados no inverno ganhariam
 * neve permanente.
 */
public final class SeasonalClimate {
    /** Abaixo desta temperatura do Minecraft a água congela e a chuva vira neve. */
    public static final float FREEZING = 0.15F;

    private SeasonalClimate() {
    }

    /**
     * Se o gelo e a neve do bioma acompanham as estações. Ficam de fora os oceanos, os biomas quentes, os glaciais
     * (picos congelados, espinhos de gelo) e os subterrâneos, como as cavernas de gelo.
     */
    public static boolean isSeasonal(Holder<Biome> biome) {
        return !biome.is(BiomeTags.IS_OCEAN)
                && !biome.is(Tags.Biomes.IS_HOT)
                && !biome.is(Tags.Biomes.IS_ICY)
                && !biome.is(Tags.Biomes.IS_AQUATIC_ICY)
                && !biome.is(Tags.Biomes.IS_CAVE);
    }

    /** Temperatura da posição, com a altitude e a estação. */
    public static float temperature(Level level, Biome biome, BlockPos pos, SeasonState state) {
        return applySeason(((BiomeInvoker) (Object) biome).terracore$getTemperature(pos, level.getSeaLevel()), state);
    }

    /**
     * Soma a variação da estação a uma temperatura natural.
     *
     * <p>O começo da primavera é tão frio quanto o do inverno, porque a curva do ano é simétrica. Para que a primavera
     * seja sempre de degelo, nela a estação não leva abaixo do congelamento um lugar que não é frio por natureza.
     */
    public static float applySeason(float natural, SeasonState state) {
        float seasonal = natural + state.temperatureOffset();
        return state.is(Season.SPRING) && natural >= FREEZING ? Math.max(seasonal, FREEZING) : seasonal;
    }

    /** Transforma em neve a chuva dos biomas que a estação esfriou o bastante. */
    public static Biome.Precipitation adjustPrecipitation(Level level, BlockPos pos, Biome.Precipitation original) {
        if (original != Biome.Precipitation.RAIN) {
            return original;
        }
        SeasonState state = Seasons.get(level);
        if (state.temperatureOffset() >= 0) {
            return original;
        }
        Holder<Biome> biome = level.getBiome(pos);
        return isSeasonal(biome) && temperature(level, biome.value(), pos, state) < FREEZING ? Biome.Precipitation.SNOW : original;
    }
}
