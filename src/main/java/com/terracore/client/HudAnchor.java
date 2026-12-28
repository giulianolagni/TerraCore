package com.terracore.client;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Canto da tela em que o HUD é ancorado. Não referencia classes exclusivas do cliente. */
public enum HudAnchor implements TranslatableEnum {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT;

    boolean isRight() {
        return this == TOP_RIGHT || this == BOTTOM_RIGHT;
    }

    boolean isBottom() {
        return this == BOTTOM_LEFT || this == BOTTOM_RIGHT;
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terracore.hud_anchor." + this.name().toLowerCase(Locale.ROOT));
    }
}
