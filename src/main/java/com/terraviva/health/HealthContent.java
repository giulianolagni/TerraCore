package com.terraviva.health;

import com.terraviva.TerraViva;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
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

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraViva.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TerraViva.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, TerraViva.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WaterContent>> WATER_CONTENT = COMPONENTS.registerComponentType(
            "water_content", builder -> builder.persistent(WaterContent.CODEC).networkSynchronized(WaterContent.STREAM_CODEC));

    public static final DeferredItem<CanteenItem> LEATHER_CANTEEN = ITEMS.registerItem("leather_canteen", CanteenItem::new,
            properties -> properties.stacksTo(1).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK));
    public static final DeferredItem<Item> CHARCOAL_FILTER = ITEMS.registerSimpleItem("charcoal_filter",
            properties -> properties.durability(FILTER_USES));

    static final Supplier<RecipeSerializer<FilterWaterRecipe>> FILTER_WATER = SERIALIZERS.register("filter_water",
            () -> new RecipeSerializer<>(FilterWaterRecipe.CODEC, FilterWaterRecipe.STREAM_CODEC));

    /** Pontos de hidratação de cada comida ou bebida, no data map {@code terraviva:hydration}. */
    public static final DataMapType<Item, Float> HYDRATION = DataMapType.builder(TerraViva.id("hydration"), Registries.ITEM,
            ExtraCodecs.POSITIVE_FLOAT).synced(ExtraCodecs.POSITIVE_FLOAT, true).build();

    private HealthContent() {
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
        }
    }
}
