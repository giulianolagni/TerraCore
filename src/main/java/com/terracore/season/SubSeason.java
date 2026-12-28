package com.terracore.season;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/** As três partes de uma estação, na ordem em que ocorrem. */
public enum SubSeason implements TranslatableEnum {
    EARLY,
    MID,
    LATE;

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terracore.sub_season." + this.name().toLowerCase(Locale.ROOT));
    }
}
