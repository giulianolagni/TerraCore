package com.terraviva.gametest;

import com.terraviva.config.ServerConfig;
import com.terraviva.core.ModEffects;
import com.terraviva.health.CanteenItem;
import com.terraviva.health.HealthContent;
import com.terraviva.health.Thirst;
import com.terraviva.health.VitalsTicker;
import com.terraviva.health.WaterContent;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Sede, cantil e purificação da água. */
@ForEachTest(idPrefix = "health_", groups = "health")
public final class HealthGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    private static final float STRAIGHT_DOWN = 90;

    private HealthGameTests() {
    }

    private static ItemStack canteen(int sips, boolean purified) {
        ItemStack stack = new ItemStack(HealthContent.LEATHER_CANTEEN.get());
        stack.set(HealthContent.WATER_CONTENT.get(), new WaterContent(sips, purified));
        return stack;
    }

    private static ItemStack waterBottle() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }

    /** Jogador ao lado de uma fonte de água, olhando para ela. */
    private static GameTestPlayer besideWater(ExtendedGameTestHelper helper) {
        BlockPos.betweenClosed(3, 0, 3, 5, 0, 5).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        helper.setBlock(new BlockPos(4, 0, 4), Blocks.WATER);
        GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
        player.setXRot(STRAIGHT_DOWN);
        return player;
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O cantil enche na fonte com água crua, dá quatro goles e fica vazio, sem sumir")
    static void canteenFillsAndDrinks(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = besideWater(helper);
            ItemStack canteen = new ItemStack(HealthContent.LEATHER_CANTEEN.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, canteen);
            canteen.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertValueEqual(WaterContent.of(canteen), new WaterContent(CanteenItem.CAPACITY, false), "água do cantil");

            canteen = canteen(CanteenItem.CAPACITY, true);
            Thirst.set(player, 1);
            for (int sip = 1; sip <= CanteenItem.CAPACITY; sip++) {
                canteen = canteen.finishUsingItem(helper.getLevel(), player);
                helper.assertValueEqual(WaterContent.of(canteen).sips(), CanteenItem.CAPACITY - sip, "goles restantes");
            }
            helper.assertTrue(canteen.is(HealthContent.LEATHER_CANTEEN), "o cantil sumiu");
            helper.assertTrue(Thirst.of(player) >= 19, "hidratação: " + Thirst.of(player));
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O caldeirão enche o cantil e perde um nível; sobre uma fogueira a água já sai fervida")
    static void cauldron(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 2));
            var full = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
            for (boolean boiling : new boolean[] {false, true}) {
                helper.setBlock(CENTER, boiling ? Blocks.CAMPFIRE : Blocks.STONE);
                helper.setBlock(CENTER.above(), full);
                ItemStack canteen = new ItemStack(HealthContent.LEATHER_CANTEEN.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, canteen);
                helper.useBlock(CENTER.above(), player);
                WaterContent water = WaterContent.of(canteen);
                helper.assertValueEqual(water, new WaterContent(CanteenItem.CAPACITY, boiling), "água do caldeirão");
                helper.assertValueEqual(helper.getBlockState(CENTER.above()).getValue(LayeredCauldronBlock.LEVEL), 2, "nível do caldeirão");
            }
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Ferver na fogueira, na fornalha ou no defumador purifica o cantil, em qualquer nível, e a garrafa")
    static void boiling(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            for (var type : List.of(RecipeType.CAMPFIRE_COOKING, RecipeType.SMELTING, RecipeType.SMOKING)) {
                for (int sips = 1; sips <= CanteenItem.CAPACITY; sips++) {
                    var input = new SingleRecipeInput(canteen(sips, false));
                    ItemStack boiled = level.recipeAccess().getRecipeFor(type, input, level).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
                    helper.assertValueEqual(WaterContent.of(boiled), new WaterContent(sips, true), "cantil fervido em " + type);
                }
                var bottle = new SingleRecipeInput(waterBottle());
                ItemStack boiled = level.recipeAccess().getRecipeFor(type, bottle, level).map(recipe -> recipe.value().assemble(bottle)).orElse(ItemStack.EMPTY);
                helper.assertTrue(boiled.is(Items.POTION) && WaterContent.of(boiled).purified(), "garrafa fervida em " + type);
                var purified = new SingleRecipeInput(canteen(2, true));
                helper.assertTrue(level.recipeAccess().getRecipeFor(type, purified, level).isEmpty(), "ferveu água já pura");
                var strange = new SingleRecipeInput(PotionContents.createItemStack(Items.POTION, Potions.HEALING));
                helper.assertTrue(level.recipeAccess().getRecipeFor(type, strange, level).isEmpty(), "ferveu uma poção");
            }
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O filtro de carvão purifica, gasta um uso e some no último")
    static void filtering(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            ItemStack filter = new ItemStack(HealthContent.CHARCOAL_FILTER.get());
            for (ItemStack water : List.of(canteen(3, false), waterBottle())) {
                CraftingInput input = CraftingInput.of(2, 1, List.of(water, filter));
                var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value();
                helper.assertTrue(WaterContent.of(recipe.assemble(input)).purified(), "não purificou " + water);
                helper.assertValueEqual(recipe.getRemainingItems(input).get(1).getDamageValue(), 1, "uso do filtro");
            }
            ItemStack worn = filter.copy();
            worn.setDamageValue(worn.getMaxDamage() - 1);
            CraftingInput last = CraftingInput.of(2, 1, List.of(canteen(3, false), worn));
            var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, last, level).orElseThrow().value();
            helper.assertTrue(recipe.getRemainingItems(last).get(1).isEmpty(), "o filtro gasto não sumiu");
            CraftingInput pure = CraftingInput.of(2, 1, List.of(canteen(3, true), filter));
            helper.assertTrue(level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, pure, level).isEmpty(), "filtrou água já pura");
            helper.succeed();
        });
    }

    @GameTest(batch = "health_raw_water")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Só a água crua causa mal-estar, e o multiplicador da config controla a chance")
    static void rawWater(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            var chance = ServerConfig.INSTANCE.health.diseaseChanceMultiplier;
            try {
                chance.set(10.0);
                Thirst.drink(player, 1, true);
                helper.assertFalse(player.hasEffect(ModEffects.UPSET_STOMACH), "água tratada fez mal");
                EventHooks.onItemUseFinish(player, waterBottle(), 0, ItemStack.EMPTY);
                helper.assertTrue(player.hasEffect(ModEffects.UPSET_STOMACH), "garrafa crua com risco máximo não fez mal");
                player.removeAllEffects();
                chance.set(0.0);
                for (int i = 0; i < 100; i++) {
                    Thirst.drink(player, 1, false);
                }
                helper.assertFalse(player.hasEffect(ModEffects.UPSET_STOMACH), "mal-estar com o risco em zero");
            } finally {
                chance.set(1.0);
            }
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Agachado e de mãos vazias dá para beber da fonte, com intervalo entre os goles")
    static void drinkingByHand(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = besideWater(helper);
            Thirst.set(player, 5);
            helper.assertFalse(VitalsTicker.drinkFromHands(player), "bebeu em pé");
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            helper.assertFalse(VitalsTicker.drinkFromHands(player), "bebeu com a mão ocupada");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.assertTrue(VitalsTicker.drinkFromHands(player), "não bebeu");
            helper.assertTrue(Thirst.of(player) > 6, "hidratação: " + Thirst.of(player));
            helper.assertFalse(VitalsTicker.drinkFromHands(player), "bebeu sem intervalo");
            helper.succeed();
        });
    }

    @GameTest(timeoutTicks = 600, batch = "health_thirst")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Com o servidor rodando, a sede avisa, depois fere; desligar o módulo encerra tudo")
    static void dehydration(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.requireDifficulty(Difficulty.NORMAL);
            var toggle = ServerConfig.INSTANCE.health.enabled;
            helper.addEndListener(success -> toggle.set(true));
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            Thirst.set(player, 5);
            float health = player.getHealth();
            helper.startSequence()
                    .thenIdle(40)
                    .thenExecute(() -> {
                        helper.assertTrue(player.hasEffect(ModEffects.DEHYDRATION), "sem aviso de sede");
                        helper.assertTrue(Thirst.of(player) < 5, "a sede não aumentou");
                        helper.assertValueEqual(player.getHealth(), health, "vida só com aviso");
                        Thirst.set(player, 0);
                        player.getFoodData().setFoodLevel(10);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(player.getHealth() < health, "a sede extrema não feriu"))
                    .thenExecute(() -> toggle.set(false))
                    .thenIdle(40)
                    .thenExecute(() -> helper.assertFalse(player.hasEffect(ModEffects.DEHYDRATION), "efeito com o módulo desligado"))
                    .thenSucceed();
        });
    }
}
