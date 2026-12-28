package com.terraviva.client;

import com.terraviva.disaster.DisasterType;

/** Contas da neblina dos desastres. */
final class FogMath {
    private static final int DAY = 24000;
    private static final int DUSK = 12500;
    private static final int DAWN = 22500;
    private static final int TWILIGHT = 1000;
    private static final float MIN_SKY_LIGHT = 8;
    private static final float FULL_SKY_LIGHT = 15;

    private FogMath() {
    }

    /** Distância, em blocos, que ainda se enxerga no auge do evento. */
    static float visibility(DisasterType type) {
        return switch (type) {
            case MONSOON -> 64;
            case HEAT_WAVE -> 192;
            case GALE -> 28;
            case BLIZZARD -> 20;
        };
    }

    /** Densidade de 0 a 1 ao ar livre. A neblina do vendaval é noturna. */
    static double density(DisasterType type, double strength, long clockTime) {
        return Math.clamp(strength, 0, 1) * (type == DisasterType.GALE ? nightness(clockTime) : 1);
    }

    /** 0 de dia, 1 de noite, com transição no crepúsculo. */
    static double nightness(long clockTime) {
        long time = Math.floorMod(clockTime, DAY);
        return Math.clamp(Math.min(time - DUSK, DAWN + TWILIGHT - time) / (double) TWILIGHT, 0, 1);
    }

    /** A neblina fica do lado de fora: some aos poucos onde a luz do céu não chega, como a da chuva no jogo. */
    static double outdoors(int skyLight) {
        return Math.clamp((skyLight - MIN_SKY_LIGHT) / (FULL_SKY_LIGHT - MIN_SKY_LIGHT), 0, 1);
    }

    /** Aproxima uma distância da visibilidade do evento. É geométrica, para o avanço parecer uniforme, e nunca aumenta. */
    static float shorten(float distance, float visibility, double density) {
        return distance <= visibility ? distance : (float) (distance * Math.pow(visibility / distance, density));
    }
}
