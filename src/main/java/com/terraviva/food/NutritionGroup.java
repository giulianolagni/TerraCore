package com.terraviva.food;

import com.terraviva.TerraViva;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Grupos de alimentos da dieta. Um item pertence a cada grupo cuja tag {@code terraviva:nutrition/<grupo>} o contém. */
public enum NutritionGroup implements TranslatableEnum {
    PROTEIN,
    VEGETABLE,
    GRAIN,
    FRUIT;

    private final TagKey<Item> tag = TagKey.create(Registries.ITEM, TerraViva.id("nutrition/" + this.name().toLowerCase(Locale.ROOT)));

    public TagKey<Item> tag() {
        return this.tag;
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terraviva.nutrition." + this.name().toLowerCase(Locale.ROOT));
    }
}
