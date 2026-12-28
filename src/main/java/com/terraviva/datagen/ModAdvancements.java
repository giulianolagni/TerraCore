package com.terraviva.datagen;

import com.terraviva.TerraViva;
import com.terraviva.almanac.AlmanacModule;
import com.terraviva.core.ModEffects;
import com.terraviva.disaster.DisasterContent;
import com.terraviva.ecology.FloraContent;
import com.terraviva.engineering.EngineeringContent;
import com.terraviva.forge.ForgeContent;
import com.terraviva.health.HealthContent;
import com.terraviva.shelter.ShelterContent;
import com.terraviva.thermal.ClothingContent;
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
                .rootDisplay(AlmanacModule.ALMANAC.get(), title("root"), description("root"), TerraViva.id("gui/advancements/backgrounds/wilds"),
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

        AdvancementHolder tent = this.obtain(root, "tent", ShelterContent.PORTABLE_TENT_ITEM.get());
        this.collect(tent, "winter_clothes", ClothingContent.FUR_SET.get(1).get(), AdvancementType.GOAL,
                AdvancementRequirements.Strategy.AND, ClothingContent.FUR_SET);

        AdvancementHolder forge = this.obtain(root, "forge", ForgeContent.FORGE.asItem());
        this.obtain(forge, "quenching_oil", ForgeContent.QUENCHING_OIL.get());
        AdvancementHolder boiler = this.obtain(forge, "steam_boiler", EngineeringContent.STEAM_BOILER.asItem());
        this.collect(boiler, "climate_suit", ClothingContent.CLIMATE_CHESTPLATE.get(), AdvancementType.CHALLENGE,
                AdvancementRequirements.Strategy.AND, ClothingContent.CLIMATE_SET);

        AdvancementHolder barometer = this.obtain(root, "barometer", DisasterContent.BAROMETER.get());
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
        return Component.translatable("advancements.terraviva." + name + ".title");
    }

    private static Component description(String name) {
        return Component.translatable("advancements.terraviva." + name + ".description");
    }

    private static String id(String name) {
        return TerraViva.MOD_ID + ":" + FOLDER + name;
    }
}
