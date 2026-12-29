package com.terracore.client;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Áreas da tela ocupadas pelos painéis do mod no último quadro, para um não ficar por cima do outro. Cada painel publica a
 * sua ao se desenhar e a retira quando não aparece.
 */
final class HudLayout {
    private static HudMath.@Nullable Rect status;
    private static HudMath.@Nullable Rect minimap;

    private HudLayout() {
    }

    static void setStatus(HudMath.@Nullable Rect area) {
        status = area;
    }

    static void setMinimap(HudMath.@Nullable Rect area) {
        minimap = area;
    }

    static HudMath.@Nullable Rect minimap() {
        return minimap;
    }

    /** O que o inspetor não pode cobrir. */
    static List<HudMath.Rect> panels() {
        List<HudMath.Rect> panels = new ArrayList<>(2);
        if (status != null) {
            panels.add(status);
        }
        if (minimap != null) {
            panels.add(minimap);
        }
        return panels;
    }
}
