package com.terracore.client;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Como a hidratação aparece na tela. Não referencia classes exclusivas do cliente. */
public enum HydrationStyle implements TranslatableEnum {
    /** Uma gota que esvazia, no painel do TerraCore. */
    PANEL,
    /** Dez gotas acima da barra de fome. */
    BAR;

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terracore.hydration_style." + this.name().toLowerCase(Locale.ROOT));
    }
}
