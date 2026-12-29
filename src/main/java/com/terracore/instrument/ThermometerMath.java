package com.terracore.instrument;

/** Escala do termômetro: 16 marcas de 4 °C, de -20 °C a 40 °C. */
public final class ThermometerMath {
    public static final int MAX_READING = 15;
    static final double MIN_CELSIUS = -20;
    static final double CELSIUS_PER_MARK = 4;
    /** Folga, em marcas, antes de mudar. Evita que o sinal oscile com a temperatura entre duas marcas. */
    private static final double HYSTERESIS = 0.65;

    private ThermometerMath() {
    }

    /** Marca mais próxima da temperatura, de 0 a 15. */
    public static int reading(double celsius) {
        return (int) Math.clamp(Math.round(marks(celsius)), 0, MAX_READING);
    }

    /** Nova marca a partir da atual, que só muda quando a temperatura se afasta dela de verdade. */
    static int next(double celsius, int current) {
        double marks = Math.clamp(marks(celsius), 0, MAX_READING);
        return Math.abs(marks - current) < HYSTERESIS ? current : reading(celsius);
    }

    private static double marks(double celsius) {
        return (celsius - MIN_CELSIUS) / CELSIUS_PER_MARK;
    }
}
