package com.terracore.thermal;

import com.terracore.TerraCore;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Roupas próprias do mod: peles para o frio, linho para o calor e o traje climatizado. O isolamento vem das tags de {@link Clothing}. */
public final class ClothingContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);

    public static final TagKey<Item> REPAIRS_FUR = TagKey.create(Registries.ITEM, TerraCore.id("repairs_fur_armor"));
    public static final TagKey<Item> REPAIRS_LINEN = TagKey.create(Registries.ITEM, TerraCore.id("repairs_linen_armor"));

    public static final ResourceKey<EquipmentAsset> FUR_ASSET = asset("fur");
    public static final ResourceKey<EquipmentAsset> LINEN_ASSET = asset("linen");
    public static final ResourceKey<EquipmentAsset> CLIMATE_ASSET = asset("climate_suit");

    /** Protege pouco mais que o couro: a vantagem é o calor. */
    private static final ArmorMaterial FUR = material(8, 1, 2, 3, 1, 12, SoundEvents.ARMOR_EQUIP_LEATHER, 0, REPAIRS_FUR, FUR_ASSET);
    private static final ArmorMaterial LINEN = material(5, 1, 1, 2, 1, 15, SoundEvents.ARMOR_EQUIP_LEATHER, 0, REPAIRS_LINEN, LINEN_ASSET);
    private static final ArmorMaterial CLIMATE = material(24, 2, 5, 6, 2, 10, SoundEvents.ARMOR_EQUIP_IRON, 1, ItemTags.REPAIRS_IRON_ARMOR, CLIMATE_ASSET);

    public static final DeferredItem<Item> FUR_PELT = ITEMS.registerSimpleItem("fur_pelt");
    public static final DeferredItem<Item> LINEN_CLOTH = ITEMS.registerSimpleItem("linen_cloth");

    public static final DeferredItem<Item> FUR_HAT = armor("fur_hat", Item::new, FUR, ArmorType.HELMET);
    public static final DeferredItem<Item> FUR_COAT = armor("fur_coat", Item::new, FUR, ArmorType.CHESTPLATE);
    public static final DeferredItem<Item> FUR_PANTS = armor("fur_pants", Item::new, FUR, ArmorType.LEGGINGS);
    public static final DeferredItem<Item> FUR_BOOTS = armor("fur_boots", Item::new, FUR, ArmorType.BOOTS);

    public static final DeferredItem<Item> LINEN_HOOD = armor("linen_hood", Item::new, LINEN, ArmorType.HELMET);
    public static final DeferredItem<Item> LINEN_TUNIC = armor("linen_tunic", Item::new, LINEN, ArmorType.CHESTPLATE);
    public static final DeferredItem<Item> LINEN_PANTS = armor("linen_pants", Item::new, LINEN, ArmorType.LEGGINGS);
    public static final DeferredItem<Item> LINEN_SHOES = armor("linen_shoes", Item::new, LINEN, ArmorType.BOOTS);

    public static final DeferredItem<Item> CLIMATE_HELMET = armor("climate_helmet", Item::new, CLIMATE, ArmorType.HELMET);
    public static final DeferredItem<ClimateChestplateItem> CLIMATE_CHESTPLATE = armor("climate_chestplate", ClimateChestplateItem::new, CLIMATE, ArmorType.CHESTPLATE);
    public static final DeferredItem<Item> CLIMATE_LEGGINGS = armor("climate_leggings", Item::new, CLIMATE, ArmorType.LEGGINGS);
    public static final DeferredItem<Item> CLIMATE_BOOTS = armor("climate_boots", Item::new, CLIMATE, ArmorType.BOOTS);

    /** Cada conjunto, sempre na ordem cabeça, peito, pernas e pés. */
    public static final List<DeferredItem<? extends Item>> FUR_SET = List.of(FUR_HAT, FUR_COAT, FUR_PANTS, FUR_BOOTS);
    public static final List<DeferredItem<? extends Item>> LINEN_SET = List.of(LINEN_HOOD, LINEN_TUNIC, LINEN_PANTS, LINEN_SHOES);
    public static final List<DeferredItem<? extends Item>> CLIMATE_SET = List.of(CLIMATE_HELMET, CLIMATE_CHESTPLATE, CLIMATE_LEGGINGS, CLIMATE_BOOTS);

    private ClothingContent() {
    }

    private static ResourceKey<EquipmentAsset> asset(String name) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, TerraCore.id(name));
    }

    private static ArmorMaterial material(int durability, int boots, int legs, int chest, int helmet, int enchantability, Holder<SoundEvent> sound,
                                          float toughness, TagKey<Item> repair, ResourceKey<EquipmentAsset> asset) {
        return new ArmorMaterial(durability, Map.of(ArmorType.BOOTS, boots, ArmorType.LEGGINGS, legs, ArmorType.CHESTPLATE, chest, ArmorType.HELMET, helmet),
                enchantability, sound, toughness, 0, repair, asset);
    }

    private static <T extends Item> DeferredItem<T> armor(String name, Function<Item.Properties, T> factory, ArmorMaterial material, ArmorType type) {
        return ITEMS.registerItem(name, factory, properties -> properties.humanoidArmor(material, type));
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(ClothingContent::fillCreativeTabs);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            FUR_SET.forEach(event::accept);
            LINEN_SET.forEach(event::accept);
            CLIMATE_SET.forEach(event::accept);
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(FUR_PELT);
            event.accept(LINEN_CLOTH);
        }
    }
}
