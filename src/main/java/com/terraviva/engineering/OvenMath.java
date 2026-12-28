package com.terraviva.engineering;

/** Aquecimento e resfriamento do forno de tijolo. O calor vai de 0 (frio) a 1 (tijolos em brasa). */
final class OvenMath {
    /** Tempo de fogo que leva o forno frio ao calor máximo. */
    static final double HEATING_TICKS = 1200;
    /** Tempo que o forno cheio de calor leva para esfriar: dez horas do jogo. */
    static final double COOLING_TICKS = 10000;
    static final int MAX_WARMTH = 4;

    private OvenMath() {
    }

    /**
     * Estado do forno.
     *
     * @param burnTicks ticks de fogo que o combustível ainda rende
     * @param heat      calor guardado nos tijolos
     */
    record State(double burnTicks, double heat) {
    }

    /** Avança o forno de uma vez, mesmo que tenham passado horas com o chunk descarregado. */
    static State advance(State state, double elapsed, double consumption, double retention) {
        double burning = consumption <= 0 ? (state.burnTicks > 0 ? elapsed : 0) : Math.min(elapsed, state.burnTicks / consumption);
        double heat = Math.min(1, state.heat + burning / HEATING_TICKS);
        heat = Math.max(0, heat - (elapsed - burning) / (COOLING_TICKS * retention));
        return new State(Math.max(0, state.burnTicks - burning * consumption), heat);
    }

    /** Nível de calor mostrado no bloco. Aceso, nunca é zero. */
    static int warmth(State state) {
        int level = Math.min(MAX_WARMTH, (int) Math.ceil(state.heat * MAX_WARMTH));
        return state.burnTicks > 0 ? Math.max(1, level) : level;
    }

    /** Velocidade do cozimento: a normal com o forno bem quente e metade dela no morno. Frio, não assa. */
    static double cookingSpeed(int warmth) {
        return warmth == 0 ? 0 : warmth >= 3 ? 1 : 0.5;
    }
}
