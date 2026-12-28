package com.terracore.thermal;

/**
 * Quanto o traje climatizado precisa aquecer ou resfriar, e quanto isso gasta. A carga é medida em graus vezes segundos:
 * corrigir 30 graus por um minuto gasta 1800.
 *
 * @param cold  graus acrescentados contra o frio
 * @param heat  graus acrescentados contra o calor
 * @param spent carga gasta
 */
record ClimateControl(float cold, float heat, int spent) {
    /** Graus que cada peça consegue corrigir. O conjunto completo chega a 50. */
    static final double DEGREES_PER_PIECE = 12.5;

    /** Com o núcleo criogênico, cada peça resfria o dobro e cada grau resfriado gasta a metade. O aquecimento não muda. */
    static final double CRYOGENIC_REACH = 2;
    static final double CRYOGENIC_COST = 0.5;

    static final ClimateControl IDLE = new ClimateControl(0, 0, 0);

    /**
     * Corrige só o que o isolamento comum não cobre. Dentro da faixa de conforto não gasta nada.
     *
     * @param passive   isolamento de tudo o que o jogador veste, sem energia
     * @param tolerance graus que ampliam a faixa de conforto
     * @param pieces    peças do traje em uso
     * @param cryogenic se o peitoral tem o núcleo criogênico
     */
    static ClimateControl regulate(double surroundings, Insulation passive, double tolerance, int pieces, boolean cryogenic, int charge, double seconds,
                                   double consumption) {
        double tooCold = BodyMath.COMFORT_LOW - tolerance - (surroundings + passive.cold());
        double tooHot = surroundings - passive.heat() - (BodyMath.COMFORT_HIGH + tolerance);
        boolean cold = surroundings < BodyMath.COMFORT_LOW - tolerance && tooCold > 0;
        boolean hot = surroundings > BodyMath.COMFORT_HIGH + tolerance && tooHot > 0;
        if (charge <= 0 || pieces <= 0 || !cold && !hot) {
            return IDLE;
        }
        boolean reinforced = hot && cryogenic;
        double degrees = Math.min(cold ? tooCold : tooHot, pieces * DEGREES_PER_PIECE * (reinforced ? CRYOGENIC_REACH : 1));
        int spent = Math.min(charge, (int) Math.ceil(degrees * seconds * consumption * (reinforced ? CRYOGENIC_COST : 1)));
        return new ClimateControl(cold ? (float) degrees : 0, hot ? (float) degrees : 0, spent);
    }
}
