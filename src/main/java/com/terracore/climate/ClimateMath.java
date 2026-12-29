package com.terracore.climate;

import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;

/** Fórmulas da temperatura do ar, em graus Celsius. Não dependem de {@code Level} nem da config. */
public final class ClimateMath {
    private static final double SNOW_POINT = 0.15;
    private static final double TEMPERATE_POINT = 0.8;
    private static final double TEMPERATE_CELSIUS = 20;

    private static final int WARMEST_TICK = 8000;
    private static final int TICKS_PER_DAY = 24000;
    private static final double DAY_WARMING = 4;
    private static final double NIGHT_COOLING = 6;
    private static final double DRY_NIGHT_COOLING = 18;

    private static final double SUNLIGHT = 3;
    private static final double RAIN = -4;
    private static final double SNOWFALL = -3;

    /** Temperatura estável do subsolo, qualquer que seja a estação. */
    public static final double UNDERGROUND_CELSIUS = 12;
    private static final int UNDERGROUND_START = 4;
    private static final int UNDERGROUND_FADE = 12;

    private ClimateMath() {
    }

    /**
     * Converte a escala do Minecraft. O ponto de neve (0,15) equivale a 0 °C, a planície (0,8) a 20 °C e o deserto (2,0)
     * a 36 °C. Fora da faixa temperada a escala é comprimida, para que os extremos continuem habitáveis com preparo.
     */
    public static double toCelsius(double temperature) {
        if (temperature < SNOW_POINT) {
            return (temperature - SNOW_POINT) * 20;
        }
        if (temperature < TEMPERATE_POINT) {
            return (temperature - SNOW_POINT) * TEMPERATE_CELSIUS / (TEMPERATE_POINT - SNOW_POINT);
        }
        return TEMPERATE_CELSIUS + (temperature - TEMPERATE_POINT) * 40 / 3;
    }

    /** Variação ao longo do dia: mais quente no meio da tarde, mais fria de madrugada. Lugares secos esfriam mais. */
    public static double dayNightOffset(long clockTicks, boolean dry) {
        double phase = Math.cos(2 * Math.PI * (Math.floorMod(clockTicks, TICKS_PER_DAY) - WARMEST_TICK) / TICKS_PER_DAY);
        return phase >= 0 ? phase * DAY_WARMING : phase * (dry ? DRY_NIGHT_COOLING : NIGHT_COOLING);
    }

    public static double weatherOffset(Biome.Precipitation falling, boolean sunlit) {
        return switch (falling) {
            case RAIN -> RAIN;
            case SNOW -> SNOWFALL;
            case NONE -> sunlit ? SUNLIGHT : 0;
        };
    }

    /**
     * Velocidade da contagem até a chuva começar ou parar. Em 2 ela começa duas vezes mais cedo e dura cerca de 40% a mais;
     * em 0 nunca começa.
     */
    static double precipitationCountdownSpeed(boolean raining, double multiplier) {
        return raining ? 1 / precipitationDuration(multiplier) : multiplier;
    }

    /**
     * Quanto dura uma precipitação em relação ao normal. É a raiz do multiplicador, porque ele também muda a frequência. Em
     * 0 só restam as iniciadas por comando, com a duração normal.
     */
    public static double precipitationDuration(double multiplier) {
        return multiplier == 0 ? 1 : Math.sqrt(multiplier);
    }

    /** Leva a temperatura da superfície à do subsolo conforme a profundidade, em blocos. */
    public static double underground(double surfaceCelsius, int depth) {
        return Mth.lerp(undergroundFraction(depth), surfaceCelsius, UNDERGROUND_CELSIUS);
    }

    /** Quanto o subsolo isola da superfície: 0 perto dela e 1 a partir de 16 blocos. */
    static double undergroundFraction(int depth) {
        return Math.clamp((double) (depth - UNDERGROUND_START) / UNDERGROUND_FADE, 0, 1);
    }
}
