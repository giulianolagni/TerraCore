package com.terraviva.season;

/**
 * Posição do Sol ao longo do ano e duração do dia e da noite.
 *
 * <p>O dia vai do nascer ao pôr do sol do relógio (0 a 12000) e a noite ocupa o resto. Só a velocidade do relógio
 * muda: o ciclo completo sempre leva 24000 ticks reais, então o ano tem a mesma duração em qualquer configuração.
 */
public final class SolarCycle {
    /** Horário do relógio em que o dia dá lugar à noite. */
    public static final int SUNSET = SeasonDate.TICKS_PER_DAY / 2;

    private static final double MID_SUMMER = 0.375;
    private static final double DAYLIGHT_VARIATION = 0.125;
    private static final double MIN_DAYLIGHT = 0.1;
    private static final double MAX_DAYLIGHT = 0.9;

    private SolarCycle() {
    }

    /** Altura relativa do Sol: 1 no meio do verão, -1 no meio do inverno, 0 no meio da primavera e do outono. */
    public static double declination(double yearProgress) {
        return Math.cos(2 * Math.PI * (yearProgress - MID_SUMMER));
    }

    /** Parte do ciclo real de 24000 ticks que é dia. O limite garante que sempre haja dia e noite. */
    public static double daylightFraction(double yearProgress, double variationMultiplier) {
        double fraction = 0.5 + DAYLIGHT_VARIATION * variationMultiplier * declination(yearProgress);
        return Math.clamp(fraction, MIN_DAYLIGHT, MAX_DAYLIGHT);
    }

    public static boolean isDaytime(long clockTicks) {
        return Math.floorMod(clockTicks, SeasonDate.TICKS_PER_DAY) < SUNSET;
    }

    /** Velocidade do relógio para que o período atual dure a fração desejada. Sempre positiva. */
    public static float clockRate(double daylightFraction, boolean daytime) {
        return (float) (0.5 / (daytime ? daylightFraction : 1 - daylightFraction));
    }
}
