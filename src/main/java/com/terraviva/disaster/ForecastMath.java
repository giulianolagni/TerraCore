package com.terraviva.disaster;

/** Leituras do barômetro e da estação meteorológica. */
public final class ForecastMath {
    /** Pressão média ao nível do mar, em hPa. */
    static final int NORMAL_PRESSURE = 1013;
    public static final int ACTIVE_SIGNAL = 15;
    private static final int MAX_WARNING_SIGNAL = 14;

    private ForecastMath() {
    }

    /**
     * Sinal de redstone da estação: 0 sem previsão, de 1 a 14 conforme o evento se aproxima. Durante o evento vale
     * {@link #ACTIVE_SIGNAL}.
     */
    public static int warningSignal(long ticksUntil, long horizon) {
        if (ticksUntil > horizon) {
            return 0;
        }
        double proximity = 1 - Math.clamp((double) ticksUntil / horizon, 0, 1);
        return 1 + (int) Math.round(proximity * (MAX_WARNING_SIGNAL - 1));
    }

    /** Pressão do ar enquanto um evento se aproxima. A variação chega ao máximo quando ele começa. */
    static int pressure(DisasterType type, long ticksUntil, long horizon) {
        double proximity = 1 - Math.clamp((double) ticksUntil / horizon, 0, 1);
        return NORMAL_PRESSURE + (int) Math.round(type.pressureChange() * proximity);
    }
}
