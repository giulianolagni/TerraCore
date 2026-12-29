package com.terracore.client;

/** Quando aparecem o vapor da respiração e os vaga-lumes. */
final class MicroEffectMath {
    /** Abaixo desta temperatura o ar que sai da boca condensa. */
    static final double VAPOR_CELSIUS = 2;
    private static final double DENSE_VAPOR_CELSIUS = -12;

    /** Uma respiração a cada três segundos, da qual só a saída do ar aparece. */
    private static final int BREATH_TICKS = 60;
    private static final int EXHALE_TICKS = 8;

    private static final double FIREFLY_CELSIUS = 12;
    private static final double WARM_NIGHT_CELSIUS = 18;

    private MicroEffectMath() {
    }

    /** Se este é um instante em que o ser solta o ar. O id evita que um rebanho respire em coro. */
    static boolean exhales(int entityId, int tick) {
        return Math.floorMod(tick + entityId * 17, BREATH_TICKS) < EXHALE_TICKS;
    }

    /** Opacidade do vapor, de 0 a 1: zero a partir de 2 °C e mais denso quanto mais frio. */
    static double vapor(double celsius) {
        return celsius >= VAPOR_CELSIUS ? 0
                : 0.35 + 0.65 * Math.clamp((VAPOR_CELSIUS - celsius) / (VAPOR_CELSIUS - DENSE_VAPOR_CELSIUS), 0, 1);
    }

    /** Quantidade de vaga-lumes, de 0 a 1, em uma noite de verão. */
    static double fireflies(double nightness, double rain, double celsius) {
        double warmth = Math.clamp((celsius - FIREFLY_CELSIUS) / (WARM_NIGHT_CELSIUS - FIREFLY_CELSIUS), 0, 1);
        return Math.clamp(nightness, 0, 1) * (1 - Math.clamp(rain, 0, 1)) * warmth;
    }
}
