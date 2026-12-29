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

    /** Tigela, garrafa e pote, que têm o próprio espaço na panela e no barril de fermentação. */
    public static final TagKey<Item> SERVING_CONTAINERS = tag("serving_containers");
    /** Conservas, que duram um ano do calendário, seja qual for a duração das estações. */
    public static final TagKey<Item> PRESERVES = tag("preserves");

    // Ingredientes das receitas da panela.
    public static final TagKey<Item> COOKING_MEAT = tag("cooking/meat");
    public static final TagKey<Item> COOKING_VEGETABLES = tag("cooking/vegetables");
    public static final TagKey<Item> COOKING_GRAINS = tag("cooking/grains");

    /** Gelo e neve que cabem em um copo ou no cantil. */
    public static final TagKey<Item> DRINK_ICE = tag("drink_ice");

    private FoodTags() {
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, TerraCore.id(path));
    }
}
