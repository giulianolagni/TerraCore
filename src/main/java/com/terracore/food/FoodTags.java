package com.terracore.food;

import com.terracore.TerraCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** Tags de itens que definem o que cada bloco de conservação aceita. */
public final class FoodTags {
    /** Insumo do barril de salga. */
    public static final TagKey<Item> SALT = tag("salt");
    public static final TagKey<Item> SALTABLE = tag("saltable");
    public static final TagKey<Item> SMOKABLE = tag("smokable");
    /** Combustíveis do defumador. A duração vem do próprio item. */
    public static final TagKey<Item> SMOKING_FUEL = tag("smoking_fuel");

    private FoodTags() {
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, TerraCore.id(path));
    }
}
