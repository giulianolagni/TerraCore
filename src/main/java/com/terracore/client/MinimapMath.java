package com.terracore.client;

/** Contas do minimapa, sem depender da tela. */
final class MinimapMath {
    private static final double[] ZOOMS = {0.5, 1, 2, 4};

    private MinimapMath() {
    }

    /** Próxima aproximação da tecla que as percorre: depois da maior, volta à menor. */
    static double nextZoom(double current) {
        for (double zoom : ZOOMS) {
            if (zoom > current * 1.01) {
                return zoom;
            }
        }
        return ZOOMS[0];
    }

    /** Opacidade de uma criatura que está em outra altura: some aos poucos quem está muito acima ou abaixo. */
    static double heightFade(double difference) {
        return Math.clamp(1 - (Math.abs(difference) - 8) / 32, 0.25, 1);
    }

    /** Opacidade da seta do vento: apagada na calmaria, quando só lembra a última direção. */
    static double windAlpha(double speed) {
        return Math.clamp(0.35 + speed, 0.35, 0.95);
    }

    /** Escala do texto para caber na largura, sem ficar menor do que se consegue ler. */
    static float textScale(int textWidth, int available) {
        return textWidth <= available ? 1 : Math.max(0.5F, (float) available / textWidth);
    }
}
