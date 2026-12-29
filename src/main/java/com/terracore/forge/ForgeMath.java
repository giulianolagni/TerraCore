package com.terracore.forge;

/** Fórmulas do fio e do calor do metal. Não dependem de {@code Level} nem da config. */
public final class ForgeMath {
    /** Bônus de um fio novo. */
    public static final double SHARP_DAMAGE = 0.15;
    public static final double SHARP_MINING = 0.20;
    /** Parte do fio, de 0 a 1, abaixo da qual o bônus começa a cair. */
    private static final double DULLING_BELOW = 0.5;
    /** Passadas no rebolo que levam uma lâmina cega ao fio máximo. */
    public static final int STROKES_TO_FULL = 4;
    private static final int MIN_EDGE = 32;
    private static final int MAX_EDGE = 512;

    static final float ROOM_CELSIUS = 20;
    /** Calor máximo das brasas. */
    public static final float MAX_CELSIUS = 1000;
    /** Calor mínimo para que o resfriamento tempere o metal. */
    public static final float QUENCH_CELSIUS = 750;
    /** A partir daqui segurar o metal sem proteção queima. */
    public static final float BURN_CELSIUS = 300;
    /** Abaixo daqui o metal é considerado frio. */
    public static final float COLD_CELSIUS = 50;
    static final float HEAT_PER_STROKE = 250;
    /** Leva cerca de 25 segundos do calor máximo até o mínimo para a têmpera. */
    private static final double COOLING_PER_TICK = 0.0006;

    private ForgeMath() {
    }

    /** Usos que um fio completo aguenta: metade da durabilidade, dentro de limites. */
    public static int edgeCapacity(int maxDamage) {
        return Math.clamp(maxDamage / 2, MIN_EDGE, MAX_EDGE);
    }

    static int sharpen(int edge, int capacity) {
        return Math.min(capacity, edge + Math.ceilDiv(capacity, STROKES_TO_FULL));
    }

    /** Parte do bônus em vigor, de 0 a 1: inteiro até a metade do fio, e depois cai até sumir. */
    static double keenness(int edge, int capacity) {
        return capacity <= 0 ? 0 : Math.clamp((double) edge / capacity / DULLING_BELOW, 0, 1);
    }

    static float heated(float celsius, double rateMultiplier) {
        return (float) Math.min(MAX_CELSIUS, celsius + HEAT_PER_STROKE * rateMultiplier);
    }

    /** Resfriamento natural: rápido no começo e mais lento perto da temperatura ambiente. */
    static float cooled(float celsius, long ticks, double rateMultiplier) {
        return (float) (ROOM_CELSIUS + (celsius - ROOM_CELSIUS) * Math.exp(-COOLING_PER_TICK * rateMultiplier * Math.max(0, ticks)));
    }

    /** Chance de um ponto de desgaste não contar, para que a ferramenta dure {@code bonus} a mais em média. */
    static double wearAvoidance(double bonus) {
        return bonus <= 0 ? 0 : 1 - 1 / (1 + bonus);
    }
}
