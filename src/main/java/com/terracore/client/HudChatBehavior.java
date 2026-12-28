package com.terracore.client;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/** O que o painel faz nos cantos de baixo enquanto o chat está aberto. Não referencia classes exclusivas do cliente. */
public enum HudChatBehavior implements TranslatableEnum {
    /** Some aos poucos e volta quando o chat fecha. */
    HIDE,
    /** Sobe para cima do chat, ou some se não couber ali. */
    RAISE,
    /** Fica onde está. */
    KEEP;

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terracore.hud_chat_behavior." + this.name().toLowerCase(Locale.ROOT));
    }
}
