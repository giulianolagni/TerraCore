package com.terracore.health;

import com.terracore.core.Humidity;

/** Fórmulas da sede. A hidratação vai de 0 a 20, como a fome. */
public final class HydrationMath {
    public static final float MAX = 20;
    /** A partir daqui para baixo há um efeito leve. */
    public static final float THIRSTY = 6;

    /** Em repouso e clima ameno, um cantil cheio dura cerca de um dia do jogo. */
    private static final double SECONDS_TO_EMPTY = 1500;
    private static final double SPRINTING = 2;
    private static final double SICK = 2;
    private static final double HEAT_START = 28;
    private static final double PER_HOT_DEGREE = 0.05;
    private static final double MAX_HEAT = 2;
    private static final double DROUGHT = 0.6;
    private static final double MAX_DRYNESS = 2;
    private static final double ARID_AIR = 0.25;

    private HydrationMath() {
    }

    /**
     * Pontos perdidos por segundo.
     *
     * @param celsius temperatura em volta do jogador; só o calor acelera a sede
     * @param dryness secura do ar em uma onda de calor, 1 na intensidade normal
     */
    static double lossPerSecond(boolean sprinting, boolean sick, double celsius, double dryness, double multiplier) {
        double heat = Math.clamp(1 + (celsius - HEAT_START) * PER_HOT_DEGREE, 1, MAX_HEAT);
        return MAX / SECONDS_TO_EMPTY * heat * (1 + DROUGHT * Math.clamp(dryness, 0, MAX_DRYNESS)) * (sprinting ? SPRINTING : 1) * (sick ? SICK : 1) * multiplier;
    }

    /** Efeito do ar normalmente seco, como o de um deserto: até 25% mais sede. O ar úmido só a aumenta pelo calor que causa. */
    static double aridityFactor(double humidity) {
        return 1 + ARID_AIR * Math.max(0, -Humidity.deviation(humidity));
    }

    static float add(float hydration, double amount) {
        return Math.clamp((float) (hydration + amount), 0F, MAX);
    }
}
