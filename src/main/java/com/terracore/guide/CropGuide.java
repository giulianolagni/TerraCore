package com.terracore.guide;

import com.terracore.agriculture.CropCalendar;
import com.terracore.config.ServerConfig;
import com.terracore.mixin.StemBlockAccessor;
import com.terracore.season.Season;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Calendário agrícola: o que se colhe de cada semente, em que estações cresce e se precisa de estufa no resto do ano. */
final class CropGuide {
    /** Colheitas sorteadas para achar também o que cai de vez em quando. */
    private static final int SAMPLES = 16;

    private CropGuide() {
    }

    static void add(GuideBuilder guide, ServerLevel level) {
        if (ServerConfig.INSTANCE.season.isEnabled()) {
            for (Item item : BuiltInRegistries.ITEM) {
                if (item instanceof BlockItem seed && CropCalendar.isCrop(seed.getBlock().defaultBlockState())) {
                    guide.add(page(level, seed));
                }
            }
        }
    }

    private static GuideRecipe.Builder page(ServerLevel level, BlockItem seed) {
        BlockState crop = seed.getBlock().defaultBlockState();
        var page = GuideRecipe.of(GuideBuilder.pageId("crop", new ItemStack(seed)), GuideCategory.CALENDAR).input(new ItemStack(seed));
        harvest(level, seed).forEach(page::output);
        Set<Season> seasons = CropCalendar.seasonsOf(crop);
        if (seasons.isEmpty()) {
            page.note(Component.translatable("terracore.tooltip.crop.all_year"));
        } else {
            page.note(Component.translatable("terracore.tooltip.crop.seasons",
                    ComponentUtils.formatList(seasons, Component.literal(", "), Season::getTranslatedName)));
            if (ServerConfig.INSTANCE.agriculture.greenhousesEnabled.getAsBoolean() && seasons.size() < Season.values().length) {
                page.note(Component.translatable("terracore.guide.note.greenhouse"));
            }
        }
        if (crop.is(CropCalendar.FROST_HARDY)) {
            page.note(Component.translatable("terracore.tooltip.crop.frost_hardy"));
        }
        return page;
    }

    /**
     * O que a planta madura rende. A semente só fica de fora quando toda colheita dá outra coisa, como o trigo: a batata é a
     * própria semente, e a venenosa cai de vez em quando.
     */
    private static List<ItemStack> harvest(ServerLevel level, BlockItem seed) {
        if (seed.getBlock() instanceof StemBlockAccessor stem) {
            return BuiltInRegistries.BLOCK.getOptional(stem.terracore$fruit()).map(fruit -> List.of(new ItemStack(fruit))).orElse(List.of());
        }
        BlockState mature = CropCalendar.mature(seed.getBlock().defaultBlockState());
        Map<Item, Integer> drops = new LinkedHashMap<>();
        seed.getBlock().getLootTable().ifPresent(key -> {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
            LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.BLOCK_STATE, mature)
                    .withParameter(LootContextParams.ORIGIN, Vec3.ZERO).withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                    .create(LootContextParamSets.BLOCK);
            // Com semente fixa, o sorteio não gasta a sequência aleatória que o mundo salva.
            for (long sample = 1; sample <= SAMPLES; sample++) {
                table.getRandomItems(params, sample).stream().map(ItemStack::getItem).distinct().forEach(drop -> drops.merge(drop, 1, Integer::sum));
            }
        });
        if (drops.entrySet().stream().anyMatch(drop -> drop.getKey() != seed && drop.getValue() == SAMPLES)) {
            drops.remove(seed);
        }
        return drops.isEmpty() ? List.of(new ItemStack(seed)) : drops.keySet().stream().map(ItemStack::new).toList();
    }
}
