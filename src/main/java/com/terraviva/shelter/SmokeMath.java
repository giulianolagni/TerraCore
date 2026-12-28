package com.terraviva.shelter;

/**
 * Exposição à fumaça, de 0 a 1. Uma fogueira em um cômodo de 64 blocos leva cerca de um minuto para chegar ao máximo;
 * em um salão grande, as frestas dão conta dela.
 */
public final class SmokeMath {
    /** A partir daqui o jogador tosse e fica mais lento. */
    public static final double COUGHING = 0.4;
    /** A partir daqui a lentidão aumenta. */
    public static final double CHOKING = 0.75;
    /** A partir daqui há dano. */
    public static final double SUFFOCATING = 1;

    private static final double REFERENCE_VOLUME = 64;
    private static final double SMALLEST_VOLUME = 16;
    private static final double SECONDS_TO_FILL = 60;
    private static final double LEAK_PER_SECOND = 1 / 300.0;
    private static final double RECOVERY_PER_SECOND = 1 / 20.0;

    private SmokeMath() {
    }

    /** Exposição depois de {@code seconds} segundos em um cômodo com essa fumaça e esse volume. */
    public static double next(double exposure, double smoke, int volume, double seconds) {
        double change = smoke <= 0
                ? -RECOVERY_PER_SECOND
                : smoke * REFERENCE_VOLUME / Math.max(volume, SMALLEST_VOLUME) / SECONDS_TO_FILL - LEAK_PER_SECOND;
        return Math.clamp(exposure + change * seconds, 0, 1);
    }
}
