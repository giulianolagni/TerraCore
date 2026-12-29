package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.food.PreparationMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/** Tela da panela de ferro e do barril de fermentação. Uma linha diz o que falta para o preparo andar. */
final class PreparationScreen extends AbstractContainerScreen<PreparationMenu> {
    private static final Identifier BACKGROUND = TerraCore.id("textures/gui/container/preparation.png");
    /** A seta da fornalha do jogo, que os pacotes de textura já redesenham. */
    private static final Identifier ARROW = Identifier.withDefaultNamespace("container/furnace/burn_progress");
    private static final int ARROW_X = 76;
    private static final int ARROW_Y = 22;
    private static final int ARROW_WIDTH = 24;
    private static final int ARROW_HEIGHT = 16;
    private static final int STATUS_Y = 62;
    private static final int STATUS_COLOR = 0xFF7A5230;

    PreparationScreen(PreparationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, this.imageWidth, this.imageHeight);
        int filled = Mth.ceil(this.menu.progress() * ARROW_WIDTH);
        if (filled > 0) {
            graphics.blitSprite(GuiPipeline.TEXTURED, ARROW, ARROW_WIDTH, ARROW_HEIGHT, 0, 0, this.leftPos + ARROW_X, this.topPos + ARROW_Y, filled, ARROW_HEIGHT);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        Component status = this.menu.describeStatus();
        graphics.text(this.font, status, (this.imageWidth - this.font.width(status)) / 2, STATUS_Y, STATUS_COLOR, false);
    }
}
