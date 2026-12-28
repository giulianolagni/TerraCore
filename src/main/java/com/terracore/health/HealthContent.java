package com.terracore.health;

import com.terracore.TerraCore;
import com.terracore.core.ModEffects;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCauldronInteractionEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Itens, componentes e receitas do módulo de saúde. */
public final class HealthContent {
    private static final int FILTER_USES = 16;
    private static final double TEA_WARMTH = 1;

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TerraCore.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, TerraCore.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WaterContent>> WATER_CONTENT = COMPONENTS.registerComponentType(
            "water_content", builder -> builder.persistent(WaterContent.CODEC).networkSynchronized(WaterContent.STREAM_CODEC));

    public static final DeferredItem<CanteenItem> LEATHER_CANTEEN = ITEMS.registerItem("leather_canteen", CanteenItem::new,
            properties -> properties.stacksTo(1).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK));
    public static final DeferredItem<Item> CHARCOAL_FILTER = ITEMS.registerSimpleItem("charcoal_filter",
            properties -> properties.durability(FILTER_USES));

    public static final DeferredItem<RemedyItem> SPLINT = ITEMS.registerItem("splint",
            properties -> RemedyItem.dressing(properties, ModEffects.FRACTURE),
            properties -> properties.stacksTo(16).component(DataComponents.CONSUMABLE, dressing(2.5F, SoundEvents.ARMOR_EQUIP_LEATHER)));
    public static final DeferredItem<RemedyItem> BANDAGE = ITEMS.registerItem("bandage",
            properties -> RemedyItem.dressing(properties, ModEffects.BLEEDING),
            properties -> properties.stacksTo(16).component(DataComponents.CONSUMABLE, dressing(1.5F, SoundEvents.ARMOR_EQUIP_GENERIC)));
    public static final DeferredItem<RemedyItem> HERBAL_TEA = ITEMS.registerItem("herbal_tea",
            properties -> RemedyItem.hotDrink(properties, TEA_WARMTH, List.of(ModEffects.COMMON_COLD, ModEffects.UPSET_STOMACH)),
            HealthContent::bottled);
    /** Bebida de frutas: aquece e alimenta um pouco, sem curar. */
    public static final DeferredItem<RemedyItem> BERRY_TEA = ITEMS.registerItem("berry_tea",
            properties -> RemedyItem.hotDrink(properties, TEA_WARMTH, List.of()),
            properties -> bottled(properties).food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).alwaysEdible().build(),
                    Consumables.DEFAULT_DRINK));

    static final Supplier<RecipeSerializer<FilterWaterRecipe>> FILTER_WATER = SERIALIZERS.register("filter_water",
            () -> new RecipeSerializer<>(FilterWaterRecipe.CODEC, FilterWaterRecipe.STREAM_CODEC));

    /** Pontos de hidratação de cada comida ou bebida, no data map {@code terracore:hydration}. */
    public static final DataMapType<Item, Float> HYDRATION = DataMapType.builder(TerraCore.id("hydration"), Registries.ITEM,
            ExtraCodecs.POSITIVE_FLOAT).synced(ExtraCodecs.POSITIVE_FLOAT, true).build();

    private HealthContent() {
    }

    private static Item.Properties bottled(Item.Properties properties) {
        return properties.stacksTo(16).usingConvertsTo(Items.GLASS_BOTTLE).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK);
    }

    private static Consumable dressing(float seconds, Holder<SoundEvent> sound) {
        return Consumable.builder().consumeSeconds(seconds).animation(ItemUseAnimation.BRUSH).sound(sound).hasConsumeParticles(false).build();
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
        modBus.addListener(HealthContent::registerDataMaps);
        modBus.addListener(HealthContent::registerCauldron);
        modBus.addListener(HealthContent::fillCreativeTabs);
    }

    private static void registerDataMaps(RegisterDataMapTypesEvent event) {
        event.register(HYDRATION);
    }

    private static void registerCauldron(RegisterCauldronInteractionEvent.Interaction event) {
        event.register(Identifier.withDefaultNamespace("water"), LEATHER_CANTEEN.get(), CanteenItem::fillFromCauldron);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(LEATHER_CANTEEN);
            event.accept(CHARCOAL_FILTER);
            event.accept(SPLINT);
            event.accept(BANDAGE);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(HERBAL_TEA);
            event.accept(BERRY_TEA);
        }
    }
}
