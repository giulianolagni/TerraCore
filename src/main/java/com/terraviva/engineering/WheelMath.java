package com.terraviva.engineering;

/** Regras da roda d'água. */
final class WheelMath {
    static final int MAX_FLOW = 3;
    private static final int SIGNAL_PER_FLOW = 5;
    private static final double FREEZING_CELSIUS = 0;
    /** Folga para descongelar, para que ela não trave e solte sem parar em cima do limite. */
    private static final double THAWING_CELSIUS = 2;
    private static final int WATER_PER_FLOW = 50;

    private WheelMath() {
    }

    static boolean isFrozen(boolean wasFrozen, double celsius) {
        return celsius < (wasFrozen ? THAWING_CELSIUS : FREEZING_CELSIUS);
    }

    /** Força da roda: uma por lado com correnteza, até três. */
    static int flow(int streams) {
        return Math.clamp(streams, 0, MAX_FLOW);
    }

    static int signal(int flow, boolean frozen) {
        return frozen ? 0 : flow * SIGNAL_PER_FLOW;
    }

    /** Água, em milibaldes, que a roda ergue a cada segundo. */
    static int pumped(int flow, boolean frozen) {
        return frozen ? 0 : flow * WATER_PER_FLOW;
    }
}
