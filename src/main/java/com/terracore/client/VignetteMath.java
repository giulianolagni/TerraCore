package com.terracore.client;

/** Força do gelo e do calor nas bordas da tela, a partir da temperatura do corpo em graus Celsius. */
final class VignetteMath {
    private static final double FROST_START = 36;
    private static final double FROST_FULL = 32.5;
    private static final double HEAT_START = 38;
    private static final double HEAT_FULL = 41.5;

    /** Nunca cobre a tela por inteiro: é um aviso, não um obstáculo. */
    private static final double MAX_FROST = 0.75;
    private static final double MAX_HEAT = 0.55;

    private static final double PULSE_TICKS = 45;
    private static final double PULSE_DEPTH = 0.3;

    private VignetteMath() {
    }

    static double frost(double body) {
        return MAX_FROST * Math.clamp((FROST_START - body) / (FROST_START - FROST_FULL), 0, 1);
    }

    static double heat(double body) {
        return MAX_HEAT * Math.clamp((body - HEAT_START) / (HEAT_FULL - HEAT_START), 0, 1);
    }

    /** Ondulação lenta do calor, entre 0,7 e 1. */
    static double pulse(double ticks) {
        return 1 - PULSE_DEPTH * (0.5 + 0.5 * Math.cos(2 * Math.PI * ticks / PULSE_TICKS));
    }
}
