package com.terracore.client;

import com.terracore.health.HydrationMath;
import org.jspecify.annotations.Nullable;

/** Contas do HUD, sem depender da tela. */
final class HudMath {
    static final int ICON = 16;
    /** Linhas transparentes acima e abaixo da gota, dentro do ícone. */
    private static final int DROP_MARGIN = 1;
    /** Do centro da tela até o fim da barra de itens, com o espaço da mão secundária. */
    private static final int HOTBAR_HALF_WIDTH = 91 + 29;
    /** Altura da linha em que se digita no chat, com a borda. */
    private static final int CHAT_INPUT_HEIGHT = 16;
    /** O histórico do chat começa a esta distância da borda de baixo da tela. */
    private static final int CHAT_HISTORY_BOTTOM = 40;
    private static final int CHAT_TRANSITION_MILLIS = 150;
    /** Espaço entre dois painéis no mesmo canto. */
    private static final int STACK_GAP = 4;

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

    /** Avanço da transição do painel quando o chat abre ou fecha: 0 com ele fechado e 1 com ele aberto. */
    static double chatProgress(double progress, boolean open, long elapsedMillis) {
        double step = (double) elapsedMillis / CHAT_TRANSITION_MILLIS;
        return Math.clamp(progress + (open ? step : -step), 0, 1);
    }

    /**
     * Tira um painel dos cantos de baixo do caminho do chat aberto. O histórico fica à esquerda; a linha de digitação ocupa
     * a largura toda. As medidas são em pixels da interface.
     *
     * @param panelLeft distância da borda esquerda da tela ao começo do painel
     * @param offsetY   margem vertical com o chat fechado
     */
    static ChatPlacement avoidChat(HudAnchor anchor, HudChatBehavior behavior, Chat chat, int screenHeight, int panelLeft, int panelHeight,
            int offsetY) {
        if (!anchor.isBottom() || behavior == HudChatBehavior.KEEP || chat.progress == 0) {
            return new ChatPlacement(offsetY, 1);
        }
        int raised = Math.max(offsetY, panelLeft < chat.width ? CHAT_HISTORY_BOTTOM + chat.historyHeight : CHAT_INPUT_HEIGHT);
        if (behavior == HudChatBehavior.HIDE || raised + panelHeight > screenHeight) {
            return new ChatPlacement(offsetY, 1 - chat.progress);
        }
        return new ChatPlacement(offsetY + (int) Math.round((raised - offsetY) * chat.progress), 1);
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

    /** Área de um painel, em pixels da interface. */
    record Rect(int x, int y, int width, int height) {
        boolean intersects(Rect other) {
            return this.x < other.x + other.width && other.x < this.x + this.width && this.y < other.y + other.height
                    && other.y < this.y + this.height;
        }
    }

    /**
     * Desvio vertical de um painel no mesmo canto de outro: os dois ficam empilhados a partir da borda.
     *
     * @param occupied área do outro painel, ou nulo se ele não aparece
     */
    static int stackedOffset(HudAnchor anchor, HudAnchor otherAnchor, @Nullable Rect occupied, int offsetY, int screenHeight) {
        if (occupied == null || anchor != otherAnchor) {
            return offsetY;
        }
        return Math.max(offsetY, STACK_GAP + (anchor.isBottom() ? screenHeight - occupied.y : occupied.y + occupied.height));
    }

    /**
     * Espaço que o chat ocupa quando está aberto.
     *
     * @param progress quanto da transição já passou, de 0 a 1
     */
    record Chat(int width, int historyHeight, double progress) {
    }

    /** Margem vertical do painel e fração da opacidade que resta. */
    record ChatPlacement(int offsetY, double visibility) {
    }
}
