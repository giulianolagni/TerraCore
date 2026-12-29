package com.terracore.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Cores e desenhos comuns à lista de itens e à tela de receitas. */
final class GuideStyle {
    static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
    static final int PANEL = 0xF0141A17;
    static final int SIDE_PANEL = 0xA0101412;
    static final int BORDER = 0xFF4F6B4C;
    static final int TEXT = 0xFFFFFFFF;
    static final int MUTED = 0xFFA8B5A6;
    static final int HOVER = 0x50FFFFFF;
    static final int MISSING = 0x70E04040;

    private GuideStyle() {
    }

    static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + height, color);
        graphics.outline(x, y, width, height, BORDER);
    }

    static void slot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.blitSprite(GuiPipeline.TEXTURED, SLOT, x, y, GuideLayout.CELL, GuideLayout.CELL);
    }

    /** Um item dentro de uma célula de 18 pixels. */
    static void item(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y) {
        graphics.fakeItem(stack, x + 1, y + 1);
        graphics.itemDecorations(font, stack, x + 1, y + 1);
    }

    static void highlight(GuiGraphicsExtractor graphics, int x, int y, int color) {
        graphics.fill(x + 1, y + 1, x + GuideLayout.CELL - 1, y + GuideLayout.CELL - 1, color);
    }

    static boolean isInCell(double mouseX, double mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + GuideLayout.CELL && mouseY >= y && mouseY < y + GuideLayout.CELL;
    }
}
