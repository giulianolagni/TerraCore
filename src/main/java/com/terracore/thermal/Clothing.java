package com.terracore.thermal;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import org.jspecify.annotations.Nullable;

/**
 * Isolamento das roupas. O padrão de cada peça vem do data map {@code terracore:clothing_insulation} ou, sem ele, das tags
 * do item. O componente, como o do forro de lã, soma-se a esse padrão.
 */
public final class Clothing {
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TerraCore.MOD_ID);

    /** Isolamento acrescentado à peça. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Insulation>> LINING = COMPONENTS.registerComponentType(
            "insulation", builder -> builder.persistent(Insulation.CODEC).networkSynchronized(Insulation.STREAM_CODEC));

    /**
     * Isolamento exato de um item, que substitui o das tags. O mod não define nenhum: existe para datapacks e outros mods. O
     * cliente o conhece, para as dicas.
     */
    public static final DataMapType<Item, Insulation> INSULATION = DataMapType.builder(TerraCore.id("clothing_insulation"), Registries.ITEM,
            Insulation.CODEC).synced(Insulation.CODEC, true).build();

    /** Couro, peles e tecidos grossos. */
    public static final TagKey<Item> WARM = tag("clothing/warm");
    /** Armaduras de metal, que esfriam no frio e esquentam no sol. */
    public static final TagKey<Item> METAL = tag("clothing/metal");
    /** Peças leves, que ajudam no calor. */
    public static final TagKey<Item> BREATHABLE = tag("clothing/breathable");
    /** Peças que aceitam forro. */
    public static final TagKey<Item> LINABLE = tag("clothing/linable");

    /** Peles, que isolam o dobro do couro e abafam no calor. */
    public static final TagKey<Item> FUR = tag("clothing/fur");
    /** Linho, que protege do sol e não aquece. */
    public static final TagKey<Item> LINEN = tag("clothing/linen");

    private static final Insulation WARM_PIECE = new Insulation(3, -1);
    private static final Insulation METAL_PIECE = new Insulation(-0.5F, -1);
    private static final Insulation BREATHABLE_PIECE = new Insulation(0, 1.5F);
    private static final Insulation FUR_PIECE = new Insulation(6, -2);
    private static final Insulation LINEN_PIECE = new Insulation(0, 3.5F);
    /** O traje climatizado sem carga. */
    private static final Insulation CLIMATE_PIECE = new Insulation(3, 1);

    private Clothing() {
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, TerraCore.id(path));
    }

    /** Isolamento de uma peça, já com o forro. */
    public static Insulation of(ItemStack stack) {
        @Nullable Insulation exact = stack.typeHolder().getData(INSULATION);
        Insulation insulation = exact == null ? fromTags(stack) : exact;
        @Nullable Insulation lining = stack.get(LINING.get());
        return lining == null ? insulation : insulation.plus(lining);
    }

    private static Insulation fromTags(ItemStack stack) {
        Insulation insulation = Insulation.NONE;
        if (stack.is(WARM)) {
            insulation = insulation.plus(WARM_PIECE);
        }
        if (stack.is(METAL)) {
            insulation = insulation.plus(METAL_PIECE);
        }
        if (stack.is(BREATHABLE)) {
            insulation = insulation.plus(BREATHABLE_PIECE);
        }
        if (stack.is(FUR)) {
            insulation = insulation.plus(FUR_PIECE);
        }
        if (stack.is(LINEN)) {
            insulation = insulation.plus(LINEN_PIECE);
        }
        if (stack.is(ClimateSuit.PIECES)) {
            insulation = insulation.plus(CLIMATE_PIECE);
        }
        return insulation;
    }

    /** Soma do que o jogador veste, com o multiplicador da config. */
    public static Insulation wornBy(Player player) {
        Insulation total = Insulation.NONE;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                total = total.plus(of(player.getItemBySlot(slot)));
            }
        }
        return total.times(ServerConfig.INSTANCE.thermal.clothingInsulationMultiplier.getAsDouble());
    }
}
