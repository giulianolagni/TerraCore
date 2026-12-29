package com.terracore.food;

import com.terracore.TerraCore;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;

/** A cozinha de inverno: panela de ferro, barril de fermentação e o que se prepara neles. */
public final class KitchenContent {
    private static final int SERVINGS_PER_STACK = 16;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TerraCore.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, TerraCore.MOD_ID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, TerraCore.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, TerraCore.MOD_ID);

    public static final Supplier<RecipeType<PreparationRecipe>> PREPARATION = RECIPE_TYPES.register("preparation", id -> RecipeType.simple(id));
    static final Supplier<RecipeSerializer<PreparationRecipe>> PREPARATION_SERIALIZER = SERIALIZERS.register("preparation",
            () -> new RecipeSerializer<>(PreparationRecipe.CODEC, PreparationRecipe.STREAM_CODEC));
    public static final DeferredHolder<MenuType<?>, MenuType<PreparationMenu>> PREPARATION_MENU = MENUS.register("preparation",
            () -> new MenuType<>(PreparationMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredBlock<IronPotBlock> IRON_POT = BLOCKS.registerBlock("iron_pot", IronPotBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL).noOcclusion());
    public static final DeferredBlock<FermentationBarrelBlock> FERMENTATION_BARREL = BLOCKS.registerBlock("fermentation_barrel",
            FermentationBarrelBlock::new, FoodContent::wooden);

    static final Supplier<BlockEntityType<IronPotBlockEntity>> IRON_POT_ENTITY =
            BLOCK_ENTITIES.register("iron_pot", () -> new BlockEntityType<>(IronPotBlockEntity::new, Set.of(IRON_POT.get())));
    static final Supplier<BlockEntityType<FermentationBarrelBlockEntity>> FERMENTATION_BARREL_ENTITY = BLOCK_ENTITIES.register("fermentation_barrel",
            () -> new BlockEntityType<>(FermentationBarrelBlockEntity::new, Set.of(FERMENTATION_BARREL.get())));

    public static final DeferredItem<BlockItem> IRON_POT_ITEM = ITEMS.registerSimpleBlockItem(IRON_POT);
    public static final DeferredItem<BlockItem> FERMENTATION_BARREL_ITEM = ITEMS.registerSimpleBlockItem(FERMENTATION_BARREL);
    /** Pote de vidro vazio, que volta depois de comer a conserva. */
    public static final DeferredItem<Item> PRESERVE_JAR = ITEMS.registerSimpleItem("preserve_jar");

    // Quentes, em tigelas: juntam dois ou três grupos da dieta e aquecem por dentro.
    public static final DeferredItem<Item> HEARTY_STEW = dish("hearty_stew", 9, 0.8F);
    public static final DeferredItem<Item> VEGETABLE_SOUP = dish("vegetable_soup", 7, 0.6F);
    public static final DeferredItem<Item> BONE_BROTH = dish("bone_broth", 6, 0.7F);

    // Geladas, em garrafas: refrescam no calor.
    public static final DeferredItem<Item> ICED_BERRY_JUICE = drink("iced_berry_juice", 3, 0.3F);
    /** Só mata a sede, como o chá quente de ervas. */
    public static final DeferredItem<Item> ICED_HERBAL_TEA = ITEMS.registerSimpleItem("iced_herbal_tea",
            properties -> bottled(properties).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK));

    // Conservas, que duram perto de um ano sem gelo.
    public static final DeferredItem<Item> PICKLED_VEGETABLES = jarred("pickled_vegetables", 6, 0.5F);
    public static final DeferredItem<Item> BERRY_JAM = jarred("berry_jam", 5, 0.5F);
    public static final DeferredItem<Item> APPLE_JAM = jarred("apple_jam", 5, 0.5F);
    public static final DeferredItem<Item> CIDER = drink("cider", 4, 0.4F);
    public static final DeferredItem<Item> MEAD = drink("mead", 5, 0.5F);

    private KitchenContent() {
    }

    private static DeferredItem<Item> dish(String name, int nutrition, float saturation) {
        return ITEMS.registerSimpleItem(name, properties -> properties.stacksTo(SERVINGS_PER_STACK).food(food(nutrition, saturation).build())
                .usingConvertsTo(Items.BOWL));
    }

    private static DeferredItem<Item> jarred(String name, int nutrition, float saturation) {
        return ITEMS.registerSimpleItem(name, properties -> properties.stacksTo(SERVINGS_PER_STACK).food(food(nutrition, saturation).build())
                .usingConvertsTo(PRESERVE_JAR.get()));
    }

    private static DeferredItem<Item> drink(String name, int nutrition, float saturation) {
        return ITEMS.registerSimpleItem(name, properties -> bottled(properties)
                .food(food(nutrition, saturation).alwaysEdible().build(), Consumables.DEFAULT_DRINK));
    }

    private static Item.Properties bottled(Item.Properties properties) {
        return properties.stacksTo(SERVINGS_PER_STACK).usingConvertsTo(Items.GLASS_BOTTLE);
    }

    private static FoodProperties.Builder food(int nutrition, float saturation) {
        return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        RECIPE_TYPES.register(modBus);
        SERIALIZERS.register(modBus);
        modBus.addListener(KitchenContent::registerCapabilities);
        modBus.addListener(KitchenContent::fillCreativeTabs);
    }

    public static List<DeferredBlock<? extends Block>> blocks() {
        return List.of(IRON_POT, FERMENTATION_BARREL);
    }

    /** Pratos quentes, na ordem do criativo. */
    public static List<DeferredItem<Item>> hotDishes() {
        return List.of(HEARTY_STEW, VEGETABLE_SOUP, BONE_BROTH);
    }

    public static List<DeferredItem<Item>> icedDrinks() {
        return List.of(ICED_BERRY_JUICE, ICED_HERBAL_TEA);
    }

    public static List<DeferredItem<Item>> preserves() {
        return List.of(PICKLED_VEGETABLES, BERRY_JAM, APPLE_JAM, CIDER, MEAD);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, IRON_POT_ENTITY.get(), WorldlyContainerWrapper::new);
        event.registerBlockEntity(Capabilities.Item.BLOCK, FERMENTATION_BARREL_ENTITY.get(), WorldlyContainerWrapper::new);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            blocks().forEach(event::accept);
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(PRESERVE_JAR);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            hotDishes().forEach(event::accept);
            icedDrinks().forEach(event::accept);
            preserves().forEach(event::accept);
        }
    }
}
