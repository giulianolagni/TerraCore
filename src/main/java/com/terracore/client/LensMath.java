package com.terracore.client;

/** Contas do inspetor, sem depender da tela. */
final class LensMath {
    static final int HEARTS_PER_ROW = 10;
    /** Criaturas com mais corações que isto mostram só o número. */
    private static final int MAX_HEARTS = 20;

    private LensMath() {
    }

    /**
     * Corações de uma criatura.
     *
     * @param full corações cheios
     * @param half se há mais meio coração
     */
    record Hearts(int total, int full, boolean half) {
        /** Arredonda para cima, como a barra de vida: quem está vivo nunca aparece com a barra vazia. */
        static Hearts of(float health, float maxHealth) {
            int halves = (int) Math.ceil(Math.max(0, health));
            return new Hearts((int) Math.ceil(maxHealth / 2), halves / 2, halves % 2 == 1);
        }

        boolean fits() {
            return this.total > 0 && this.total <= MAX_HEARTS;
        }
    }

    /** Canto do painel. Ele nunca sai da tela, e desce se for ficar por cima do que está no alto do meio, como a barra de um chefe. */
    static HudMath.Position place(double positionX, double positionY, int screenWidth, int screenHeight, int width, int height, int reserved) {
        int x = (int) Math.round(Math.max(0, screenWidth - width) * positionX);
        int y = (int) Math.round(Math.max(0, screenHeight - height) * positionY);
        boolean centered = x < screenWidth / 2 && x + width > screenWidth / 2;
        return new HudMath.Position(x, centered ? Math.max(y, reserved) : y);
    }
}
