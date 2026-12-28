package com.terraviva.disaster;

import com.terraviva.TerraViva;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocos e itens de clima. */
public final class DisasterContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraViva.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraViva.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TerraViva.MOD_ID);
    private static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, TerraViva.MOD_ID);

    public static final ResourceKey<EquipmentAsset> SNOW_BOOTS_ASSET = asset("snow_boots");
    public static final ResourceKey<EquipmentAsset> SKIS_ASSET = asset("skis");
    private static final ArmorMaterial SNOW_BOOTS_MATERIAL = new ArmorMaterial(12, Map.of(ArmorType.BOOTS, 1), 12,
            SoundEvents.ARMOR_EQUIP_LEATHER, 0, 0, ItemTags.REPAIRS_LEATHER_ARMOR, SNOW_BOOTS_ASSET);
    private static final ArmorMaterial SKIS_MATERIAL = new ArmorMaterial(10, Map.of(ArmorType.BOOTS, 1), 8,
            SoundEvents.ARMOR_EQUIP_GENERIC, 0, 0, ItemTags.PLANKS, SKIS_ASSET);

    public static final DeferredBlock<WeatherStationBlock> WEATHER_STATION = BLOCKS.registerBlock("weather_station", WeatherStationBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2, 6).requiresCorrectToolForDrops()
                    .sound(BlockSoundSets.COPPER).noOcclusion());
    public static final DeferredBlock<LightningCondenserBlock> LIGHTNING_CONDENSER = BLOCKS.registerBlock("lightning_condenser", LightningCondenserBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3, 6).requiresCorrectToolForDrops()
                    .sound(BlockSoundSets.COPPER).noOcclusion().lightLevel(state -> 2 * state.getValue(LightningCondenserBlock.CHARGE)));

    public static final Supplier<BlockEntityType<WeatherStationBlockEntity>> WEATHER_STATION_ENTITY =
            BLOCK_ENTITIES.register("weather_station", () -> new BlockEntityType<>(WeatherStationBlockEntity::new, Set.of(WEATHER_STATION.get())));

    /** Ponto de interesse que os raios procuram, separado do para-raios comum por ter outro alcance. */
    public static final ResourceKey<PoiType> CONDENSER_POI = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, TerraViva.id("lightning_condenser"));

    public static final DeferredItem<BlockItem> WEATHER_STATION_ITEM = ITEMS.registerSimpleBlockItem(WEATHER_STATION);
    public static final DeferredItem<BlockItem> LIGHTNING_CONDENSER_ITEM = ITEMS.registerSimpleBlockItem(LIGHTNING_CONDENSER);
    public static final DeferredItem<BarometerItem> BAROMETER = ITEMS.registerItem("barometer", BarometerItem::new, properties -> properties.stacksTo(1));
    public static final DeferredItem<SnowGearItem> SNOW_BOOTS = ITEMS.registerItem("snow_boots",
            properties -> new SnowGearItem(properties, 0.25, 0), properties -> properties.humanoidArmor(SNOW_BOOTS_MATERIAL, ArmorType.BOOTS));
    public static final DeferredItem<SnowGearItem> SKIS = ITEMS.registerItem("skis",
            properties -> new SnowGearItem(properties, 0.6, -0.3), properties -> properties.humanoidArmor(SKIS_MATERIAL, ArmorType.BOOTS));

    static {
        POI_TYPES.register(CONDENSER_POI.identifier().getPath(),
                () -> new PoiType(Set.copyOf(LIGHTNING_CONDENSER.get().getStateDefinition().getPossibleStates()), 0, 1));
    }

    private DisasterContent() {
    }

    private static ResourceKey<EquipmentAsset> asset(String name) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, TerraViva.id(name));
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        POI_TYPES.register(modBus);
        modBus.addListener(DisasterContent::fillCreativeTabs);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS || event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            event.accept(WEATHER_STATION);
            event.accept(LIGHTNING_CONDENSER);
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(BAROMETER);
            event.accept(SNOW_BOOTS);
            event.accept(SKIS);
        }
    }
}
