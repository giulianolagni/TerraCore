package com.terracore.season;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/** As quatro estações, na ordem em que ocorrem. */
public enum Season implements TranslatableEnum {
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER;

    public Season next() {
        return values()[(this.ordinal() + 1) % values().length];
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terracore.season." + this.name().toLowerCase(Locale.ROOT));
    }
}
