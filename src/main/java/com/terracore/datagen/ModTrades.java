package com.terracore.datagen;

import com.terracore.TerraCore;
import com.terracore.ecology.FloraContent;
import com.terracore.food.FoodStacks;
import com.terracore.food.KitchenContent;
import com.terracore.food.Preservation;
import com.terracore.village.SeasonalTrades;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.TradeCost;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.item.trading.VillagerTrade;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/** Trocas que os fazendeiros só têm em uma estação. Um datapack pode mudar os preços e acrescentar outras aos conjuntos. */
final class ModTrades {
    private static final Preservation SALTED = new Preservation(true, false);
    private static final Preservation SMOKED = new Preservation(false, true);
    private static final Preservation SALTED_AND_SMOKED = new Preservation(true, true);

    /** Por esmeralda, os açougueiros e pescadores pedem 10 bifes, 7 costeletas ou carneiros, 14 frangos, 15 bacalhaus ou 13 salmões crus. */
    private static final List<PreservedFood> PRESERVED = List.of(new PreservedFood(Items.BEEF, 6, 4), new PreservedFood(Items.PORKCHOP, 4, 3),
            new PreservedFood(Items.MUTTON, 4, 3), new PreservedFood(Items.CHICKEN, 8, 6), new PreservedFood(Items.COD, 9, 7),
            new PreservedFood(Items.SALMON, 8, 6));

    private static final int OFFERS = 3;
    private static final int PRESERVED_USES = 16;
    private static final int PLANT_USES = 4;
    private static final float REPUTATION_DISCOUNT = 0.05F;

    private ModTrades() {
    }

    static void trades(BootstrapContext<VillagerTrade> context) {
        winter().forEach(trade -> context.register(trade.key, trade.trade));
        spring().forEach(trade -> context.register(trade.key, trade.trade));
    }

    static void tradeSets(BootstrapContext<TradeSet> context) {
        tradeSet(context, SeasonalTrades.WINTER, winter());
        tradeSet(context, SeasonalTrades.SPRING, spring());
    }

    private static void tradeSet(BootstrapContext<TradeSet> context, ResourceKey<TradeSet> key, List<Entry> entries) {
        var trades = context.lookup(Registries.VILLAGER_TRADE);
        context.register(key, new TradeSet(HolderSet.direct(entries.stream().map(entry -> trades.getOrThrow(entry.key)).toList()),
                ContextIntProviders.exactly(OFFERS), false, Optional.of(key.identifier().withPrefix("trade_set/"))));
    }

    private static List<Entry> winter() {
        List<Entry> entries = new ArrayList<>();
        for (PreservedFood food : PRESERVED) {
            entries.add(preserved("salted_", food.item, SALTED, food.count));
            entries.add(preserved("smoked_", food.item, SMOKED, food.count));
            entries.add(preserved("salted_smoked_", food.item, SALTED_AND_SMOKED, food.bestCount));
        }
        entries.add(jarred(KitchenContent.PICKLED_VEGETABLES.get(), 3));
        entries.add(jarred(KitchenContent.BERRY_JAM.get(), 4));
        entries.add(jarred(KitchenContent.APPLE_JAM.get(), 4));
        entries.add(jarred(KitchenContent.CIDER.get(), 4));
        entries.add(jarred(KitchenContent.MEAD.get(), 2));
        return entries;
    }

    /** Conservas em potes e garrafas, por esmeralda. */
    private static Entry jarred(Item item, int count) {
        return new Entry(key("winter/" + name(item)), VillagerTrade.builder(new TradeCost(item, count), new ItemStackTemplate(Items.EMERALD),
                PRESERVED_USES, 2, REPUTATION_DISCOUNT).build());
    }

    private static Entry preserved(String prefix, Item item, Preservation preservation, int count) {
        TradeCost cost = new TradeCost(item.builtInRegistryHolder(), ContextIntProviders.exactly(count),
                DataComponentExactPredicate.expect(FoodStacks.PRESERVATION.get(), preservation));
        return new Entry(key("winter/" + prefix + name(item)),
                VillagerTrade.builder(cost, new ItemStackTemplate(Items.EMERALD), PRESERVED_USES, 2, REPUTATION_DISCOUNT).build());
    }

    private static List<Entry> spring() {
        return List.of(plant(Items.TORCHFLOWER_SEEDS, 1, 4), plant(Items.PITCHER_POD, 1, 4), plant(Items.CHERRY_SAPLING, 1, 3),
                plant(Items.PALE_OAK_SAPLING, 1, 5), plant(FloraContent.MEDICINAL_HERB_ITEM.get(), 3, 1),
                plant(FloraContent.WILD_RASPBERRY_ITEM.get(), 3, 1), plant(FloraContent.GOLDEN_CHANTERELLE_ITEM.get(), 2, 2));
    }

    private static Entry plant(Item item, int count, int emeralds) {
        return new Entry(key("spring/" + name(item)), VillagerTrade.builder(new TradeCost(Items.EMERALD, emeralds),
                new ItemStackTemplate(item, count), PLANT_USES, 5, REPUTATION_DISCOUNT).build());
    }

    private static String name(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    private static ResourceKey<VillagerTrade> key(String path) {
        return ResourceKey.create(Registries.VILLAGER_TRADE, TerraCore.id("farmer/" + path));
    }

    private record PreservedFood(Item item, int count, int bestCount) {
    }

    private record Entry(ResourceKey<VillagerTrade> key, VillagerTrade trade) {
    }
}
