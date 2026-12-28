package com.terraviva.agriculture;

/** Fórmulas de crescimento, solo e geada. Não dependem de {@code Level} nem da config. */
public final class FarmingMath {
    /** Fertilidade da terra recém-arada. Nela as plantas crescem e rendem como no jogo original. */
    public static final float NATURAL_FERTILITY = 50;
    public static final float MAX_FERTILITY = 100;

    public static final int TICKS_PER_DAY = 24000;
    /** Pontos que um dia de descanso devolve. Uma terra esgotada se refaz em cinco dias. */
    static final float FALLOW_PER_DAY = 10;
    /** Pontos que a troca de cultura devolve a uma terra gasta. */
    static final float ROTATION_RECOVERY = 3;

    private static final double EXHAUSTED_GROWTH = 0.4;
    private static final double RICH_GROWTH = 1.3;
    private static final double EXHAUSTED_YIELD = 0.6;
    private static final double RICH_YIELD = 1.4;

    /** Abaixo desta temperatura, em graus Celsius, a geada mata. */
    static final double SEVERE_FROST = -3;
    private static final double FROST_CHANCE_PER_DEGREE = 0.02;
    private static final double MAX_FROST_CHANCE = 0.2;

    private FarmingMath() {
    }

    /** Quanto a fertilidade acelera ou atrasa o crescimento. */
    public static double growthFactor(double fertility) {
        return aroundNatural(fertility, EXHAUSTED_GROWTH, RICH_GROWTH);
    }

    /** Quanto a fertilidade aumenta ou reduz a colheita. */
    public static double yieldFactor(double fertility) {
        return aroundNatural(fertility, EXHAUSTED_YIELD, RICH_YIELD);
    }

    /** Vale 1 na fertilidade natural e vai em linha reta até os valores da terra esgotada e da mais rica. */
    private static double aroundNatural(double fertility, double exhausted, double rich) {
        double distance = Math.clamp((fertility - NATURAL_FERTILITY) / NATURAL_FERTILITY, -1, 1);
        return 1 + (distance < 0 ? distance * (1 - exhausted) : distance * (rich - 1));
    }

    /** Fertilidade após um tempo sem cultivo. O descanso só leva até a natural; acima dela, nada se perde. */
    static float rested(float fertility, long ticks, double recoveryMultiplier) {
        if (fertility >= NATURAL_FERTILITY || ticks <= 0) {
            return fertility;
        }
        double recovered = (double) ticks / TICKS_PER_DAY * FALLOW_PER_DAY * recoveryMultiplier;
        return (float) Math.min(NATURAL_FERTILITY, fertility + recovered);
    }

    /**
     * Fertilidade após uma colheita. Repetir a cultura consome tudo o que ela pede. Alternar poupa a terra: a rica perde
     * só metade, sem cair abaixo da natural, e a gasta se recupera um pouco.
     */
    static float harvested(float fertility, double demand, boolean rotated, double recoveryMultiplier) {
        if (!rotated) {
            return (float) Math.max(0, fertility - demand);
        }
        return (float) (fertility > NATURAL_FERTILITY
                ? Math.max(NATURAL_FERTILITY, fertility - demand / 2)
                : Math.min(NATURAL_FERTILITY, fertility + ROTATION_RECOVERY * recoveryMultiplier));
    }

    /**
     * Converte um fator em um número inteiro cuja média é o próprio fator.
     *
     * @param roll sorteio uniforme, de 0 a 1
     */
    static int roundRandomly(double factor, double roll) {
        int whole = (int) factor;
        return roll < factor - whole ? whole + 1 : whole;
    }

    /** Chance de uma planta exposta morrer a cada atualização da terra, umas 17 vezes por dia. */
    static double frostChance(double celsius) {
        return Math.clamp((SEVERE_FROST - celsius) * FROST_CHANCE_PER_DEGREE, 0, MAX_FROST_CHANCE);
    }
}
