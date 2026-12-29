package com.terracore.client;

import com.terracore.lens.LensLine;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;

/** Painel do inspetor: o ícone à esquerda e as linhas à direita, na ordem em que foram postas. */
final class LensPanel {
    private static final Identifier HEART_CONTAINER = Identifier.withDefaultNamespace("hud/heart/container");
    private static final Identifier HEART_FULL = Identifier.withDefaultNamespace("hud/heart/full");
    private static final Identifier HEART_HALF = Identifier.withDefaultNamespace("hud/heart/half");

    private static final int PADDING = 5;
    private static final int ICON_GAP = 5;
    private static final int LINE_HEIGHT = 10;
    private static final int BAR_HEIGHT = 2;
    private static final int BAR_GAP = 2;
    private static final int HEART = 9;
    private static final int HEART_SPACING = 8;
    private static final int BAR_BACKGROUND = 0x60FFFFFF;
    private static final int BAR_COLOR = 0xFF6FBF73;
    private static final int BREAKING_COLOR = 0xFFE0E0E0;
    private static final int BORDER = 0x5A7D9B76;

    private final Font font;
    private final ItemStack icon;
    private final List<Row> rows = new ArrayList<>();
    private double breaking;

    /** Uma linha do painel. */
    private sealed interface Row {
        int width(Font font);

        int height();

        void draw(GuiGraphicsExtractor graphics, Font font, int x, int y, int width);
    }

    private record TextRow(LensLine line) implements Row {
        @Override
        public int width(Font font) {
            return font.width(this.line.text());
        }

        @Override
        public int height() {
            return LINE_HEIGHT + (this.line.hasBar() ? BAR_HEIGHT + BAR_GAP : 0);
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y, int width) {
            graphics.text(font, this.line.text(), x, y, 0xFFFFFFFF);
            if (this.line.hasBar()) {
                int barY = y + LINE_HEIGHT - 1;
                graphics.fill(x, barY, x + width, barY + BAR_HEIGHT, BAR_BACKGROUND);
                graphics.fill(x, barY, x + (int) Math.round(width * this.line.fraction()), barY + BAR_HEIGHT, BAR_COLOR);
            }
        }
    }

    /** Corações como os da barra de vida, em fileiras de dez. */
    private record HeartRow(LensMath.Hearts hearts) implements Row {
        @Override
        public int width(Font font) {
            return Math.min(this.hearts.total(), LensMath.HEARTS_PER_ROW) * HEART_SPACING + 1;
        }

        @Override
        public int height() {
            return Math.ceilDiv(this.hearts.total(), LensMath.HEARTS_PER_ROW) * LINE_HEIGHT;
        }

        @Override
        public void draw(GuiGraphicsExtractor graphics, Font font, int x, int y, int width) {
            for (int i = 0; i < this.hearts.total(); i++) {
                int heartX = x + i % LensMath.HEARTS_PER_ROW * HEART_SPACING;
                int heartY = y + i / LensMath.HEARTS_PER_ROW * LINE_HEIGHT - 1;
                graphics.blitSprite(GuiPipeline.TEXTURED, HEART_CONTAINER, heartX, heartY, HEART, HEART);
                if (i < this.hearts.full()) {
                    graphics.blitSprite(GuiPipeline.TEXTURED, HEART_FULL, heartX, heartY, HEART, HEART);
                } else if (i == this.hearts.full() && this.hearts.half()) {
                    graphics.blitSprite(GuiPipeline.TEXTURED, HEART_HALF, heartX, heartY, HEART, HEART);
                }
            }
        }
    }

    /** @param icon item desenhado ao lado, ou vazio para não reservar o espaço */
    LensPanel(Font font, ItemStack icon) {
        this.font = font;
        this.icon = icon;
    }

    void add(Component text) {
        this.add(LensLine.text(text));
    }

    void add(LensLine line) {
        this.rows.add(new TextRow(line));
    }

    void addHearts(LensMath.Hearts hearts) {
        this.rows.add(new HeartRow(hearts));
    }

    /** Quanto falta para o bloco quebrar, de 0 a 1, na borda de baixo. */
    void setBreaking(double breaking) {
        this.breaking = breaking;
    }

    /**
     * @param positionX parte da largura livre da tela à esquerda do painel
     * @param reserved  altura ocupada no alto do meio da tela, que o painel não cobre
     */
    void draw(GuiGraphicsExtractor graphics, double positionX, double positionY, float scale, double opacity, int reserved) {
        int textX = PADDING + (this.icon.isEmpty() ? 0 : HudMath.ICON + ICON_GAP);
        int textWidth = this.rows.stream().mapToInt(row -> row.width(this.font)).max().orElse(0);
        int textHeight = this.rows.stream().mapToInt(Row::height).sum();
        int width = textX + textWidth + PADDING;
        int height = Math.max(textHeight - 1, this.icon.isEmpty() ? 0 : HudMath.ICON) + 2 * PADDING;
        int shownWidth = (int) Math.ceil(width * scale);
        int shownHeight = (int) Math.ceil(height * scale);
        HudMath.Position wanted = LensMath.place(positionX, positionY, graphics.guiWidth(), graphics.guiHeight(), shownWidth, shownHeight, reserved);
        HudMath.Position position = LensMath.avoid(wanted, shownWidth, shownHeight, graphics.guiWidth(), graphics.guiHeight(), HudLayout.panels());

        graphics.pose().pushMatrix();
        graphics.pose().translate(position.x(), position.y());
        graphics.pose().scale(scale);
        int background = ARGB.color((int) Math.round(opacity * 255), 0x10, 0x14, 0x12);
        // Os cantos ficam vazios, para parecerem arredondados.
        graphics.fill(1, 0, width - 1, height, background);
        graphics.fill(0, 1, 1, height - 1, background);
        graphics.fill(width - 1, 1, width, height - 1, background);
        if (opacity > 0) {
            graphics.outline(1, 1, width - 2, height - 2, BORDER);
        }
        if (!this.icon.isEmpty()) {
            graphics.fakeItem(this.icon, PADDING, PADDING);
        }
        int y = PADDING + (textHeight < HudMath.ICON && !this.icon.isEmpty() ? (HudMath.ICON - textHeight) / 2 : 0) + 1;
        for (Row row : this.rows) {
            row.draw(graphics, this.font, textX, y, textWidth);
            y += row.height();
        }
        if (this.breaking > 0) {
            graphics.fill(1, height - 2, 1 + (int) Math.round((width - 2) * Math.min(1, this.breaking)), height - 1, BREAKING_COLOR);
        }
        graphics.pose().popMatrix();
    }
}
