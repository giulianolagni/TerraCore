package com.terracore.datagen;

import com.terracore.TerraCore;
import com.terracore.almanac.AlmanacModule;
import com.terracore.atlas.AtlasModule;
import com.terracore.core.CryogenicCore;
import com.terracore.core.ModEffects;
import com.terracore.disaster.DisasterContent;
import com.terracore.ecology.FloraContent;
import com.terracore.engineering.EngineeringContent;
import com.terracore.expedition.ExpeditionContent;
import com.terracore.food.KitchenContent;
import com.terracore.forge.ForgeContent;
import com.terracore.health.HealthContent;
import com.terracore.instrument.InstrumentContent;
import com.terracore.livestock.LivestockContent;
import com.terracore.shelter.ShelterContent;
import com.terracore.thermal.ClothingContent;
import java.util.List;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.predicates.MobEffectsPredicate;
import net.minecraft.advancements.triggers.EffectsChangedTrigger;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.data.advancements.AdvancementSubProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/** A trilha de avanços, que acompanha os assuntos do almanaque. */
final class ModAdvancements extends AdvancementSubProvider {
    private static final String FOLDER = "survival/";

    ModAdvancements(BootstrapContext<Advancement> output) {
        super(output);
    }

    @Override
    public void generate() {
        AdvancementHolder root = Advancement.Builder.advancement()
                .rootDisplay(AlmanacModule.ALMANAC.get(), title("root"), description("root"), TerraCore.id("gui/advancements/backgrounds/wilds"),
                        AdvancementType.TASK, false, false, false)
                .addCriterion("almanac", InventoryChangeTrigger.TriggerInstance.hasItems(AlmanacModule.ALMANAC.get()))
                .save(this.output, id("root"));

        AdvancementHolder water = this.obtain(root, "clean_water", HealthContent.CHARCOAL_FILTER.get());
        this.collect(water, "first_aid", HealthContent.BANDAGE.get(), AdvancementType.TASK, AdvancementRequirements.Strategy.OR,
                List.of(HealthContent.BANDAGE, HealthContent.SPLINT, HealthContent.HERBAL_TEA));

        AdvancementHolder flora = this.collect(root, "forager", FloraContent.MEDICINAL_HERB_ITEM.get(), AdvancementType.TASK,
                AdvancementRequirements.Strategy.OR, wildPlants());
        this.collect(flora, "all_wild_plants", FloraContent.GOLDEN_CHANTERELLE_ITEM.get(), AdvancementType.GOAL,
                AdvancementRequirements.Strategy.AND, wildPlants());
        display(flora, "nourished", FloraContent.FOREST_STEW.get(), AdvancementType.TASK)
                .addCriterion("nourished", EffectsChangedTrigger.TriggerInstance.hasEffects(MobEffectsPredicate.Builder.effects().and(ModEffects.NOURISHED)))
                .save(this.output, id("nourished"));

        this.obtain(root, "hay_trough", LivestockContent.HAY_TROUGH_ITEM.get());
        this.obtain(root, "cartographer_compass", AtlasModule.CARTOGRAPHER_COMPASS.get());
        AdvancementHolder tent = this.obtain(root, "tent", ShelterContent.PORTABLE_TENT_ITEM.get());
        this.collect(tent, "winter_clothes", ClothingContent.FUR_SET.get(1).get(), AdvancementType.GOAL,
                AdvancementRequirements.Strategy.AND, ClothingContent.FUR_SET);

        AdvancementHolder bag = this.obtain(tent, "sleeping_bag", ExpeditionContent.SLEEPING_BAG_ITEM.get());
        this.obtain(bag, "cargo_sled", ExpeditionContent.CARGO_SLED_ITEM.get());

        AdvancementHolder pot = this.obtain(root, "iron_pot", KitchenContent.IRON_POT_ITEM.get());
        display(pot, "hot_meal", KitchenContent.HEARTY_STEW.get(), AdvancementType.TASK)
                .addCriterion("hot_meal", EffectsChangedTrigger.TriggerInstance.hasEffects(MobEffectsPredicate.Builder.effects().and(ModEffects.INTERNAL_WARMTH)))
                .save(this.output, id("hot_meal"));
        AdvancementHolder barrel = this.obtain(pot, "fermentation_barrel", KitchenContent.FERMENTATION_BARREL_ITEM.get());
        this.collect(barrel, "winter_pantry", KitchenContent.PICKLED_VEGETABLES.get(), AdvancementType.GOAL,
                AdvancementRequirements.Strategy.AND, KitchenContent.preserves());

        AdvancementHolder forge = this.obtain(root, "forge", ForgeContent.FORGE.asItem());
        this.obtain(forge, "quenching_oil", ForgeContent.QUENCHING_OIL.get());
        AdvancementHolder boiler = this.obtain(forge, "steam_boiler", EngineeringContent.STEAM_BOILER.asItem());
        this.collect(boiler, "climate_suit", ClothingContent.CLIMATE_CHESTPLATE.get(), AdvancementType.CHALLENGE,
                AdvancementRequirements.Strategy.AND, ClothingContent.CLIMATE_SET);

        this.obtain(boiler, "cryogenic_core", CryogenicCore.ITEM.get());

        AdvancementHolder barometer = this.obtain(root, "barometer", DisasterContent.BAROMETER.get());
        this.collect(barometer, "instruments", InstrumentContent.WEATHERVANE_ITEM.get(), AdvancementType.TASK, AdvancementRequirements.Strategy.AND,
                List.of(InstrumentContent.WEATHERVANE_ITEM, InstrumentContent.WALL_CALENDAR_ITEM, InstrumentContent.WALL_THERMOMETER_ITEM));
        AdvancementHolder station = this.obtain(barometer, "weather_station", DisasterContent.WEATHER_STATION.asItem());
        this.obtain(station, "lightning_condenser", DisasterContent.LIGHTNING_CONDENSER.asItem());
    }

    private static List<DeferredItem<? extends Item>> wildPlants() {
        return List.of(FloraContent.MEDICINAL_HERB_ITEM, FloraContent.WILD_RASPBERRY_ITEM, FloraContent.GOLDEN_CHANTERELLE_ITEM);
    }

    private AdvancementHolder obtain(AdvancementHolder parent, String name, Item item) {
        return display(parent, name, item, AdvancementType.TASK)
                .addCriterion(name, InventoryChangeTrigger.TriggerInstance.hasItems(item)).save(this.output, id(name));
    }

    /** Ter os itens, não necessariamente ao mesmo tempo. */
    private AdvancementHolder collect(AdvancementHolder parent, String name, Item icon, AdvancementType type,
                                      AdvancementRequirements.Strategy strategy, List<? extends DeferredItem<? extends Item>> items) {
        Advancement.Builder builder = display(parent, name, icon, type).requirements(strategy);
        items.forEach(item -> builder.addCriterion(item.getId().getPath(), InventoryChangeTrigger.TriggerInstance.hasItems(item.get())));
        return builder.save(this.output, id(name));
    }

    private static Advancement.Builder display(AdvancementHolder parent, String name, Item icon, AdvancementType type) {
        return Advancement.Builder.advancement().parent(parent).display(icon, title(name), description(name), type, true, true, false);
    }

    private static Component title(String name) {
        return Component.translatable("advancements.terracore." + name + ".title");
    }

    private static Component description(String name) {
        return Component.translatable("advancements.terracore." + name + ".description");
    }

    private static String id(String name) {
        return TerraCore.MOD_ID + ":" + FOLDER + name;
    }
}
