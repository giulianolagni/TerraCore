package com.terracore.client;

import java.util.List;

/** Contas do inspetor, sem depender da tela. */
final class LensMath {
    static final int HEARTS_PER_ROW = 10;
    /** Criaturas com mais corações que isto mostram só o número. */
    private static final int MAX_HEARTS = 20;
    private static final int GAP = 3;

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

    /**
     * Tira o painel de cima dos outros: desliza para o lado se couber ao lado deles e, senão, desce para baixo deles. Se nem
     * assim couber na tela, fica onde estava.
     */
    static HudMath.Position avoid(HudMath.Position wanted, int width, int height, int screenWidth, int screenHeight, List<HudMath.Rect> panels) {
        List<HudMath.Rect> blocking = panels.stream().filter(new HudMath.Rect(wanted.x(), wanted.y(), width, height)::intersects).toList();
        for (HudMath.Rect panel : blocking) {
            for (int x : new int[] {panel.x() - GAP - width, panel.x() + panel.width() + GAP}) {
                if (x >= 0 && x + width <= screenWidth && isFree(new HudMath.Rect(x, wanted.y(), width, height), panels)) {
                    return new HudMath.Position(x, wanted.y());
                }
            }
        }
        for (HudMath.Rect panel : blocking) {
            int y = panel.y() + panel.height() + GAP;
            if (y + height <= screenHeight && isFree(new HudMath.Rect(wanted.x(), y, width, height), panels)) {
                return new HudMath.Position(wanted.x(), y);
            }
        }
        return wanted;
    }

    private static boolean isFree(HudMath.Rect area, List<HudMath.Rect> panels) {
        return panels.stream().noneMatch(area::intersects);
    }
}
