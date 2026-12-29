package com.terracore.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** Painel do HUD: linhas de ícones, cada um com até duas linhas curtas de texto ao lado. */
final class HudPanel {
    private static final int ICON = HudMath.ICON;
    private static final int ROW_HEIGHT = 18;
    private static final int ROW_GAP = 2;
    private static final int TEXT_GAP = 4;
    private static final int ENTRY_GAP = 4;
    private static final int PADDING = 3;
    /** Altura das letras, sem o espaço entre linhas. */
    private static final int GLYPH_HEIGHT = 8;
    private static final double BACKGROUND_ALPHA = 0.35;
    /** Opacidade mínima que a fonte do jogo ainda desenha como transparente. */
    private static final int MIN_ALPHA = 4;

    private final Font font;
    private final List<List<Entry>> rows = new ArrayList<>();

    HudPanel(Font font) {
        this.font = font;
    }

    void addRow(Entry entry) {
        this.rows.add(List.of(entry));
    }

    /** Vários ícones na mesma linha. Uma lista vazia não ocupa espaço. */
    void addRow(List<Entry> entries) {
        if (!entries.isEmpty()) {
            this.rows.add(List.copyOf(entries));
        }
    }

    boolean isEmpty() {
        return this.rows.isEmpty();
    }

    /**
     * Desenha o painel. Nas âncoras à direita, os ícones ficam à direita do texto.
     *
     * @param barsHeight   altura das barras do jogo no meio da tela, que o painel não cobre
     * @param chatBehavior como o painel desvia do chat aberto
     */
    void draw(GuiGraphicsExtractor graphics, HudAnchor anchor, int offsetX, int offsetY, float scale, double maxOpacity, boolean background,
              int barsHeight, HudChatBehavior chatBehavior, HudMath.Chat chat) {
        int padding = background ? PADDING : 0;
        int width = this.rows.stream().mapToInt(this::rowWidth).max().orElse(0) + 2 * padding;
        int height = this.rows.size() * (ROW_HEIGHT + ROW_GAP) - ROW_GAP + 2 * padding;
        int reach = offsetX + (int) Math.ceil(width * scale);
        var placement = HudMath.avoidChat(anchor, chatBehavior, chat, graphics.guiHeight(), anchor.isRight() ? graphics.guiWidth() - reach : offsetX,
                (int) Math.ceil(height * scale), HudMath.clearOfHotbar(anchor, graphics.guiWidth(), reach, offsetY, barsHeight));
        double opacity = maxOpacity * placement.visibility();
        if (opacity * 255 < MIN_ALPHA) {
            return;
        }
        var position = HudMath.place(anchor, (int) (graphics.guiWidth() / scale), (int) (graphics.guiHeight() / scale), width, height,
                (int) (offsetX / scale), (int) (placement.offsetY() / scale));

        HudLayout.setStatus(new HudMath.Rect((int) (position.x() * scale), (int) (position.y() * scale), (int) Math.ceil(width * scale),
                (int) Math.ceil(height * scale)));

        graphics.pose().pushMatrix();
        graphics.pose().scale(scale);
        if (background) {
            drawBackground(graphics, position.x(), position.y(), width, height, opacity);
        }
        int y = position.y() + padding;
        for (List<Entry> row : this.rows) {
            int x = anchor.isRight() ? position.x() + width - padding : position.x() + padding;
            for (Entry entry : row) {
                int entryWidth = this.width(entry);
                this.draw(graphics, entry, anchor.isRight() ? x - entryWidth : x, y, anchor.isRight(), opacity);
                x += anchor.isRight() ? -entryWidth - ENTRY_GAP : entryWidth + ENTRY_GAP;
            }
            y += ROW_HEIGHT + ROW_GAP;
        }
        graphics.pose().popMatrix();
    }

    private static void drawBackground(GuiGraphicsExtractor graphics, int x, int y, int width, int height, double opacity) {
        int color = ARGB.black((int) Math.round(opacity * BACKGROUND_ALPHA * 255));
        // Três faixas, para os cantos ficarem arredondados.
        graphics.fill(x + 1, y, x + width - 1, y + 1, color);
        graphics.fill(x, y + 1, x + width, y + height - 1, color);
        graphics.fill(x + 1, y + height - 1, x + width - 1, y + height, color);
    }

    private int rowWidth(List<Entry> row) {
        return row.stream().mapToInt(this::width).sum() + (row.size() - 1) * ENTRY_GAP;
    }

    private int width(Entry entry) {
        return entry.lines.isEmpty() ? ICON : ICON + TEXT_GAP + this.textWidth(entry);
    }

    private int textWidth(Entry entry) {
        return entry.lines.stream().mapToInt(this.font::width).max().orElse(0);
    }

    private void draw(GuiGraphicsExtractor graphics, Entry entry, int x, int y, boolean mirrored, double opacity) {
        int iconX = mirrored ? x + this.width(entry) - ICON : x;
        int iconY = y + (ROW_HEIGHT - ICON) / 2;
        float iconAlpha = (float) (opacity * (entry.alert ? HudMath.alertAlpha(Util.getMillis()) : 1));
        graphics.blitSprite(GuiPipeline.TEXTURED, entry.icon, iconX, iconY, ICON, ICON, iconAlpha);
        if (entry.fill != null && entry.fill.height > 0) {
            int empty = ICON - entry.fill.height;
            graphics.blitSprite(GuiPipeline.TEXTURED, entry.fill.icon, ICON, ICON, 0, empty, iconX, iconY + empty, ICON, entry.fill.height,
                    ARGB.white(iconAlpha));
        }
        int textY = y + (ROW_HEIGHT - (entry.lines.size() - 1) * this.font.lineHeight - GLYPH_HEIGHT) / 2;
        for (Component line : entry.lines) {
            int textX = mirrored ? iconX - TEXT_GAP - this.font.width(line) : iconX + ICON + TEXT_GAP;
            graphics.text(this.font, line, textX, textY, ARGB.white((float) opacity));
            textY += this.font.lineHeight;
        }
    }

    /**
     * Um indicador.
     *
     * @param fill  ícone desenhado por cima, só até certa altura
     * @param alert se o ícone pulsa
     */
    record Entry(Identifier icon, @Nullable Fill fill, List<Component> lines, boolean alert) {
        static Entry of(Identifier icon, Component... lines) {
            return new Entry(icon, null, List.of(lines), false);
        }
    }

    /** Parte cheia de um ícone, medida a partir de baixo. */
    record Fill(Identifier icon, int height) {
    }
}
