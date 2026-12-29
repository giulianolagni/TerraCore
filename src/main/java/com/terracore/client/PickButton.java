package com.terracore.client;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** Botão pequeno com um desenho no lugar do texto. O texto aparece na dica e é lido pelo narrador. */
final class PickButton extends AbstractButton {
    private final Face face;
    private final Runnable action;
    private final BooleanSupplier selected;

    /** Desenha o botão a partir do canto superior esquerdo dele. */
    @FunctionalInterface
    interface Face {
        void draw(GuiGraphicsExtractor graphics, int x, int y);
    }

    PickButton(int x, int y, int size, Component description, Face face, BooleanSupplier selected, Runnable action) {
        super(x, y, size, size, description);
        this.face = face;
        this.selected = selected;
        this.action = action;
        this.setTooltip(Tooltip.create(description));
    }

    @Override
    public void onPress(InputWithModifiers input) {
        this.action.run();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        boolean chosen = this.selected.getAsBoolean();
        graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), chosen ? GuideStyle.BORDER : GuideStyle.SIDE_PANEL);
        this.face.draw(graphics, this.getX(), this.getY());
        if (chosen || this.isHighlighted()) {
            graphics.outline(this.getX(), this.getY(), this.getWidth(), this.getHeight(), chosen ? GuideStyle.TEXT : GuideStyle.MUTED);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
