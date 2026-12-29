package com.terracore.client;

/** Decide quando o jogador está debaixo da terra. Passar por baixo de uma árvore ou de um telhado não conta. */
final class CaveDetector {
    /** Rocha acima da cabeça para contar como caverna. */
    private static final int MIN_DEPTH = 8;
    /** Tempo no estado novo antes de trocar, para a boca de uma caverna não alternar o mapa. */
    private static final int CONFIRM_TICKS = 10;

    private boolean underground;
    private int pending;

    /**
     * Avança um tick.
     *
     * @param depth    distância até o bloco mais alto da coluna
     * @param skyLight luz do céu onde o jogador está, de 0 a 15
     */
    boolean tick(int depth, int skyLight) {
        boolean covered = depth >= MIN_DEPTH && skyLight == 0;
        this.pending = covered == this.underground ? 0 : this.pending + 1;
        if (this.pending >= CONFIRM_TICKS) {
            this.underground = covered;
            this.pending = 0;
        }
        return this.underground;
    }

    void reset() {
        this.underground = false;
        this.pending = 0;
    }
}
