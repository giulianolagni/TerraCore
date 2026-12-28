package com.terracore.food;

import com.terracore.TerraCore;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Grupos de alimentos da dieta. Um item pertence a cada grupo cuja tag {@code terracore:nutrition/<grupo>} o contém. */
public enum NutritionGroup implements TranslatableEnum {
    PROTEIN,
    VEGETABLE,
    GRAIN,
    FRUIT;

    private final TagKey<Item> tag = TagKey.create(Registries.ITEM, TerraCore.id("nutrition/" + this.name().toLowerCase(Locale.ROOT)));

    public TagKey<Item> tag() {
        return this.tag;
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terracore.nutrition." + this.name().toLowerCase(Locale.ROOT));
    }
}
