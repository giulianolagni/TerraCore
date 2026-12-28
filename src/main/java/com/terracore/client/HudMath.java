package com.terracore.client;

import com.terracore.health.HydrationMath;

/** Contas do HUD, sem depender da tela. */
final class HudMath {
    static final int ICON = 16;
    /** Linhas transparentes acima e abaixo da gota, dentro do ícone. */
    private static final int DROP_MARGIN = 1;
    /** Do centro da tela até o fim da barra de itens, com o espaço da mão secundária. */
    private static final int HOTBAR_HALF_WIDTH = 91 + 29;
    private static final int ALERT_PERIOD_MILLIS = 1600;
    private static final double ALERT_MIN_ALPHA = 0.45;

    private HudMath() {
    }

    /** Canto superior esquerdo de um painel. Um painel que caiba na tela nunca sai dela, qualquer que seja a margem. */
    static Position place(HudAnchor anchor, int screenWidth, int screenHeight, int width, int height, int offsetX, int offsetY) {
        int x = anchor.isRight() ? screenWidth - offsetX - width : offsetX;
        int y = anchor.isBottom() ? screenHeight - offsetY - height : offsetY;
        return new Position(Math.clamp(x, 0, Math.max(0, screenWidth - width)), Math.clamp(y, 0, Math.max(0, screenHeight - height)));
    }

    /**
     * Margem vertical de um painel que não pode cobrir a barra de itens. Nos cantos de baixo, um painel que chega até ela
     * sobe para cima das barras de vida e fome; um estreito fica no canto. As medidas são em pixels da interface.
     *
     * @param reach      distância da borda lateral da tela ao fim do painel
     * @param barsHeight altura ocupada pelas barras do jogo, a partir de baixo
     */
    static int clearOfHotbar(HudAnchor anchor, int screenWidth, int reach, int offsetY, int barsHeight) {
        boolean overlaps = anchor.isBottom() && reach > screenWidth / 2 - HOTBAR_HALF_WIDTH;
        return overlaps ? Math.max(offsetY, barsHeight) : offsetY;
    }

    /** Termômetro que representa a temperatura do ar. */
    static String thermometer(int celsius) {
        if (celsius <= 0) {
            return "freezing";
        }
        if (celsius < 12) {
            return "cold";
        }
        if (celsius <= 27) {
            return "mild";
        }
        return celsius <= 35 ? "warm" : "hot";
    }

    /** Linhas do ícone da gota que ficam cheias, contadas de baixo. Qualquer resto de água ainda aparece. */
    static int dropletFill(int hydration) {
        if (hydration <= 0) {
            return 0;
        }
        int inner = ICON - 2 * DROP_MARGIN;
        return hydration >= HydrationMath.MAX ? ICON : DROP_MARGIN + Math.max(1, (int) (hydration * inner / HydrationMath.MAX));
    }

    static int hydrationPercent(int hydration) {
        return Math.round(hydration * 100 / HydrationMath.MAX);
    }

    /** Opacidade de um ícone de alerta, que pulsa devagar entre visível e quase apagado. */
    static double alertAlpha(long millis) {
        double wave = (Math.cos(2 * Math.PI * (millis % ALERT_PERIOD_MILLIS) / ALERT_PERIOD_MILLIS) + 1) / 2;
        return ALERT_MIN_ALPHA + (1 - ALERT_MIN_ALPHA) * wave;
    }

    record Position(int x, int y) {
    }
}
