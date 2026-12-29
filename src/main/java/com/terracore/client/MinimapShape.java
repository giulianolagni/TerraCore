package com.terracore.client;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Forma do minimapa. Não referencia classes exclusivas do cliente. */
public enum MinimapShape implements TranslatableEnum {
    ROUND,
    SQUARE;

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terracore.minimap_shape." + this.name().toLowerCase(Locale.ROOT));
    }
}
