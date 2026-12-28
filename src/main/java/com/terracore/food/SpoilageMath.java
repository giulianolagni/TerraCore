package com.terracore.food;

import com.terracore.core.Humidity;

/** Fórmulas do ritmo de deterioração. O valor 1 é o de um alimento sem cuidados em clima ameno. */
public final class SpoilageMath {
    private static final double REFERENCE_CELSIUS = 20;
    private static final double DEGREES_TO_DOUBLE = 20;
    private static final double SLOWEST_CLIMATE = 0.4;
    private static final double FASTEST_CLIMATE = 1.75;

    private static final double SUMMER_SPEEDUP = 0.5;
    private static final double HUMID_SPEEDUP = 0.3;
    private static final double DRY_SLOWDOWN = 0.2;

    /** Fração do ritmo que resta com cada método de conservação. */
    static final double SALTED = 0.35;
    static final double SMOKED = 0.5;
    static final double CELLAR = 0.35;
    static final double INSULATED = 0.6;
    /** Dentro da parede dupla nunca faz mais calor que isto. */
    private static final double INSULATED_CELSIUS = 12;

    private SpoilageMath() {
    }

    /**
     * Efeito da estação: 1,5 no meio do verão, 0,5 no meio do inverno e 1 nos equinócios.
     *
     * @param warmth posição no ano, de -1 (meio do inverno) a 1 (meio do verão)
     */
    static double seasonFactor(double warmth) {
        return warmth >= 0 ? 1 + warmth * SUMMER_SPEEDUP : Math.pow(2, warmth);
    }

    /** Efeito da temperatura típica do lugar: dobra a cada 20 graus, dentro de limites. */
    static double climateFactor(double celsius) {
        return Math.clamp(Math.pow(2, (celsius - REFERENCE_CELSIUS) / DEGREES_TO_DOUBLE), SLOWEST_CLIMATE, FASTEST_CLIMATE);
    }

    /** Efeito da umidade: 1,3 no ar saturado, 1 no da planície e 0,8 no seco. */
    static double humidityFactor(double humidity) {
        double deviation = Humidity.deviation(humidity);
        return 1 + deviation * (deviation > 0 ? HUMID_SPEEDUP : DRY_SLOWDOWN);
    }

    /** Efeito da temperatura dentro do barril térmico. A config escala o ganho em relação a um baú no mesmo lugar. */
    static double insulatedClimate(double celsius, double multiplier) {
        double exposed = climateFactor(celsius);
        double inside = Math.min(exposed, climateFactor(INSULATED_CELSIUS)) * INSULATED;
        return exposed / (1 + (exposed / inside - 1) * multiplier);
    }

    /**
     * Combina os métodos de conservação e ajusta o benefício pela config: com 0 nada conserva, com 1 vale o padrão e com 2
     * o ganho de validade dobra.
     */
    static double preservationFactor(Preservation preservation, boolean cellar, double multiplier) {
        double remaining = (preservation.salted() ? SALTED : 1) * (preservation.smoked() ? SMOKED : 1) * (cellar ? CELLAR : 1);
        return 1 / (1 + (1 / remaining - 1) * multiplier);
    }

    /** Converte o ritmo para os milésimos guardados em {@link Freshness}. Nunca chega a zero, que é reservado ao gelo. */
    static int toRate(double factor) {
        return Math.max(1, (int) Math.round(factor * Freshness.NORMAL_RATE));
    }

    /** Fração da validade que ainda resta, de 1 (fresco) a 0 (estragado). */
    static double remaining(long age, long shelfLife) {
        return Math.clamp(1 - (double) age / shelfLife, 0, 1);
    }
}
