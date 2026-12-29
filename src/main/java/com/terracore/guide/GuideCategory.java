package com.terracore.guide;

import com.terracore.core.CryogenicCore;
import com.terracore.food.FoodContent;
import com.terracore.food.KitchenContent;
import com.terracore.forge.ForgeContent;
import com.terracore.instrument.InstrumentContent;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** Abas do guia, na ordem em que aparecem. O primeiro item de cada uma é o ícone. */
public enum GuideCategory {
    CRAFTING(() -> List.of(Items.CRAFTING_TABLE)),
    SMELTING(() -> List.of(Items.FURNACE)),
    BLASTING(() -> List.of(Items.BLAST_FURNACE)),
    SMOKING(() -> List.of(Items.SMOKER)),
    CAMPFIRE(() -> List.of(Items.CAMPFIRE, Items.SOUL_CAMPFIRE)),
    STONECUTTING(() -> List.of(Items.STONECUTTER)),
    SMITHING(() -> List.of(Items.SMITHING_TABLE)),
    SALTING(() -> List.of(FoodContent.SALTING_BARREL_ITEM)),
    IMPROVED_SMOKER(() -> List.of(FoodContent.IMPROVED_SMOKER_ITEM)),
    IRON_POT(() -> List.of(KitchenContent.IRON_POT_ITEM)),
    FERMENTATION(() -> List.of(KitchenContent.FERMENTATION_BARREL_ITEM)),
    SHARPENING(() -> List.of(ForgeContent.SHARPENING_WHEEL_ITEM)),
    TEMPERING(() -> List.of(ForgeContent.FORGE_ITEM, Items.CAULDRON)),
    ICEBOX(() -> List.of(FoodContent.ICEBOX_ITEM, CryogenicCore.ITEM)),
    CALENDAR(() -> List.of(InstrumentContent.WALL_CALENDAR, Items.FARMLAND));

    static final StreamCodec<ByteBuf, GuideCategory> STREAM_CODEC = ByteBufCodecs.idMapper(id -> values()[id], GuideCategory::ordinal);

    private final Supplier<List<ItemLike>> stations;

    GuideCategory(Supplier<List<ItemLike>> stations) {
        this.stations = stations;
    }

    /** Onde o trabalho é feito. Os usos de um destes itens incluem a aba inteira. */
    public List<Item> stations() {
        return this.stations.get().stream().map(ItemLike::asItem).toList();
    }

    public ItemStack icon() {
        return new ItemStack(this.stations.get().getFirst());
    }

    public Component title() {
        return Component.translatable("terracore.guide.category." + this.name().toLowerCase(Locale.ROOT));
    }
}
