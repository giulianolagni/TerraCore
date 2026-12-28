package com.terraviva.ecology;

import com.terraviva.config.section.EcologyConfig;

/**
 * Fórmulas da caça e da recuperação das populações.
 *
 * <p>Cada animal selvagem abatido soma um ponto de pressão à região. Até {@link #SUSTAINABLE} a população aguenta; daí em
 * diante os surgimentos naturais diminuem até pararem em {@link #MAX_PRESSURE}.
 */
public final class WildlifeMath {
    /** Abates que uma região suporta sem ficar mais vazia. */
    public static final double SUSTAINABLE = 4;
    /** Pressão em que nada mais surge. Também é o limite: caçar além disso não adia a recuperação para outro ano. */
    public static final double MAX_PRESSURE = 16;

    /** Lado de uma região, em chunks, como potência de dois. */
    private static final int REGION_SHIFT = 3;
    private static final int SEASONS_PER_YEAR = 4;

    private WildlifeMath() {
    }

    /** Coordenada da região que contém o chunk. */
    public static int region(int chunk) {
        return chunk >> REGION_SHIFT;
    }

    /** Pressão depois de um abate. Regiões mais populosas sentem menos cada um. */
    public static double afterKill(double pressure, double populationCap) {
        return Math.min(MAX_PRESSURE, pressure + 1 / populationCap);
    }

    /** Fração dos surgimentos naturais que ainda acontece, de 0 a 1. */
    public static double spawnFactor(double pressure) {
        return Math.clamp((MAX_PRESSURE - pressure) / (MAX_PRESSURE - SUSTAINABLE), 0, 1);
    }

    /** Chance de a matilha agir em cada oportunidade. Só chega a 1 no maior multiplicador, para que todos os valores contem. */
    static double actionChance(double predation) {
        return Math.clamp(predation / EcologyConfig.MAX_PREDATION, 0, 1);
    }

    /**
     * Primaveras decorridas até uma data, em anos desde o início do calendário. Só avança durante a primavera: ao longo
     * dela soma um inteiro, e no resto do ano fica parado.
     */
    static double springs(double years) {
        double year = Math.floor(years);
        return year + Math.min(1, (years - year) * SEASONS_PER_YEAR);
    }

    /**
     * Pressão que se dissipa entre duas datas. Uma primavera inteira recupera qualquer região. Se o calendário voltou,
     * nada muda.
     *
     * @param seasonal se a dimensão tem estações; sem elas a recuperação se distribui pelo ano todo
     */
    static double recovery(double fromYears, double toYears, boolean seasonal, double reproduction) {
        double elapsed = seasonal ? springs(toYears) - springs(fromYears) : toYears - fromYears;
        return Math.max(0, elapsed) * MAX_PRESSURE * reproduction;
    }
}
