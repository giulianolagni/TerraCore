package com.terracore.gametest;

import com.terracore.config.ServerConfig;
import com.terracore.core.ModEffects;
import com.terracore.ecology.FloraContent;
import com.terracore.engineering.EngineeringContent;
import com.terracore.food.Diet;
import com.terracore.food.FoodContent;
import com.terracore.food.FoodStacks;
import com.terracore.food.Freshness;
import com.terracore.food.IronPotBlock;
import com.terracore.food.KitchenContent;
import com.terracore.food.NutritionGroup;
import com.terracore.food.PreparationBlock;
import com.terracore.food.PreparationBlockEntity;
import com.terracore.food.PreparationMenu;
import com.terracore.food.PreparationStatus;
import com.terracore.food.SpoilageClock;
import com.terracore.shelter.ShelterState;
import com.terracore.thermal.BodyState;
import com.terracore.thermal.BodyTemperature;
import com.terracore.village.SeasonalTrades;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;
import org.jspecify.annotations.Nullable;

/** Panela de ferro, barril de fermentação e o efeito do que se prepara neles. */
@ForEachTest(idPrefix = "kitchen_", groups = "kitchen")
public final class KitchenGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos FIRE = new BlockPos(4, 1, 4);
    private static final BlockPos POT = FIRE.above();
    private static final long DAY = 24000;

    private KitchenGameTests() {
    }

    private static PreparationBlockEntity place(ExtendedGameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
        return helper.getBlockEntity(pos, PreparationBlockEntity.class);
    }

    private static PreparationBlockEntity potOver(ExtendedGameTestHelper helper, BlockState below) {
        EngineeringGameTests.clearAtEnd(helper);
        helper.setBlock(FIRE, below);
        return place(helper, POT, KitchenContent.IRON_POT.get());
    }

    private static BlockState lit(Block block, boolean lit) {
        return block.defaultBlockState().setValue(BlockStateProperties.LIT, lit);
    }

    /** Põe os ingredientes, um por espaço, e os recipientes. */
    private static void fill(PreparationBlockEntity block, ItemStack containers, ItemLike... ingredients) {
        block.clearContent();
        for (int slot = 0; slot < ingredients.length; slot++) {
            block.setItem(slot, new ItemStack(ingredients[slot]));
        }
        block.setItem(PreparationBlockEntity.CONTAINER_SLOT, containers);
    }

    private static void assertServed(ExtendedGameTestHelper helper, PreparationBlockEntity block, Item expected, int count) {
        ItemStack served = block.getItem(PreparationBlockEntity.OUTPUT_SLOT);
        helper.assertTrue(served.is(expected) && served.getCount() == count, "esperava " + count + " " + expected + ", veio " + served);
    }

    private static void eat(GameTestPlayer player, ItemLike food) {
        EventHooks.onItemUseFinish(player, new ItemStack(food), 0, ItemStack.EMPTY);
    }

    @GameTest(timeoutTicks = 1500)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Sobre a fogueira acesa a panela faz o ensopado, gasta uma tigela por porção e para quando o fogo apaga")
    static void potCooksOverTheCampfire(DynamicTest test) {
        test.onGameTest(helper -> {
            PreparationBlockEntity pot = potOver(helper, lit(Blocks.CAMPFIRE, true));
            fill(pot, new ItemStack(Items.BOWL, 5), Items.WHEAT, Items.BEEF, Items.CARROT);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(POT).getValue(PreparationBlock.WORKING), "não começou a cozinhar"))
                    .thenExecute(() -> helper.assertTrue(pot.getItem(PreparationBlockEntity.OUTPUT_SLOT).isEmpty(), "serviu antes da hora"))
                    .thenWaitUntil(() -> assertServed(helper, pot, KitchenContent.HEARTY_STEW.get(), 2))
                    .thenExecute(() -> {
                        helper.assertValueEqual(pot.getItem(PreparationBlockEntity.CONTAINER_SLOT).getCount(), 3, "tigelas restantes");
                        for (int slot = 0; slot < 4; slot++) {
                            helper.assertTrue(pot.getItem(slot).isEmpty(), "sobrou " + pot.getItem(slot));
                        }
                        helper.setBlock(FIRE, lit(Blocks.CAMPFIRE, false));
                        fill(pot, new ItemStack(Items.BOWL, 2), Items.CARROT, Items.POTATO, Items.BREAD);
                    })
                    .thenIdle(400)
                    .thenExecute(() -> {
                        helper.assertValueEqual(pot.status(), PreparationStatus.NEEDS_FIRE, "estado sem fogo");
                        helper.assertTrue(pot.getItem(PreparationBlockEntity.OUTPUT_SLOT).isEmpty(), "cozinhou sem fogo");
                        helper.assertFalse(helper.getBlockState(POT).getValue(PreparationBlock.WORKING), "continua fervendo sem fogo");
                    })
                    .thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Fogueiras e o forno de tijolo só aquecem a panela acesos, e ela só usa trempe sobre o que não a sustenta")
    static void potHeatSources(DynamicTest test) {
        test.onGameTest(helper -> {
            EngineeringGameTests.clearAtEnd(helper);
            for (Block source : List.of(Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE, EngineeringContent.REINFORCED_CAMPFIRE.get(), EngineeringContent.BRICK_OVEN.get())) {
                for (boolean burning : new boolean[] {true, false}) {
                    PreparationBlockEntity pot = potOver(helper, lit(source, burning));
                    fill(pot, new ItemStack(Items.BOWL, 2), Items.BONE, Items.CARROT, FloraContent.DRIED_HERBS);
                    pot.advance(helper.getLevel(), 600);
                    PreparationStatus expected = burning ? PreparationStatus.EMPTY : PreparationStatus.NEEDS_FIRE;
                    helper.assertValueEqual(pot.status(), expected, source + (burning ? " aceso" : " apagado"));
                    helper.assertValueEqual(pot.getItem(PreparationBlockEntity.OUTPUT_SLOT).is(KitchenContent.BONE_BROTH), burning, "caldo sobre " + source);
                    helper.setBlock(POT, Blocks.AIR);
                }
            }
            helper.setBlock(FIRE, Blocks.STONE);
            helper.setBlock(POT, KitchenContent.IRON_POT.get());
            helper.setBlock(FIRE, lit(Blocks.CAMPFIRE, true));
            helper.assertTrue(helper.getBlockState(POT).getValue(IronPotBlock.TRIVET), "sem trempe sobre a fogueira");
            helper.setBlock(FIRE, Blocks.STONE);
            helper.assertFalse(helper.getBlockState(POT).getValue(IronPotBlock.TRIVET), "trempe sobre pedra");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Longe do fogo a panela faz suco e chá gelados em garrafas; sobre ele, só avisa que está quente")
    static void potMakesIcedDrinks(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            PreparationBlockEntity pot = potOver(helper, Blocks.STONE.defaultBlockState());
            fill(pot, new ItemStack(Items.GLASS_BOTTLE, 4), Items.SWEET_BERRIES, Items.SNOWBALL, Items.SWEET_BERRIES);
            pot.advance(level, 200);
            assertServed(helper, pot, KitchenContent.ICED_BERRY_JUICE.get(), 2);
            fill(pot, new ItemStack(Items.GLASS_BOTTLE, 4), FloraContent.DRIED_HERBS, Items.SUGAR, Items.ICE);
            pot.advance(level, 200);
            assertServed(helper, pot, KitchenContent.ICED_HERBAL_TEA.get(), 2);

            PreparationBlockEntity hot = potOver(helper, lit(Blocks.CAMPFIRE, true));
            fill(hot, new ItemStack(Items.GLASS_BOTTLE, 4), Items.SWEET_BERRIES, Items.SNOWBALL, Items.SWEET_BERRIES);
            hot.advance(level, 2000);
            helper.assertValueEqual(hot.status(), PreparationStatus.TOO_HOT, "bebida gelada sobre o fogo");
            helper.assertTrue(hot.getItem(PreparationBlockEntity.OUTPUT_SLOT).isEmpty(), "gelou sobre o fogo");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A panela não começa com um ingrediente a mais, sem recipiente ou com o recipiente errado, e para com a saída cheia")
    static void potExplainsWhatIsMissing(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            PreparationBlockEntity pot = potOver(helper, lit(Blocks.CAMPFIRE, true));
            pot.advance(level, 1000);
            helper.assertValueEqual(pot.status(), PreparationStatus.EMPTY, "vazia");
            fill(pot, new ItemStack(Items.BOWL, 2), Items.BEEF, Items.CARROT, Items.WHEAT, Items.DIRT);
            pot.advance(level, 1000);
            helper.assertValueEqual(pot.status(), PreparationStatus.NO_RECIPE, "com terra no ensopado");
            fill(pot, ItemStack.EMPTY, Items.BEEF, Items.CARROT, Items.WHEAT);
            pot.advance(level, 1000);
            helper.assertValueEqual(pot.status(), PreparationStatus.NEEDS_CONTAINER, "sem tigelas");
            fill(pot, new ItemStack(Items.GLASS_BOTTLE, 2), Items.BEEF, Items.CARROT, Items.WHEAT);
            pot.advance(level, 1000);
            helper.assertValueEqual(pot.status(), PreparationStatus.NEEDS_CONTAINER, "com garrafas");

            fill(pot, new ItemStack(Items.BOWL, 64));
            pot.setItem(0, new ItemStack(Items.BEEF, 20));
            pot.setItem(1, new ItemStack(Items.CARROT, 20));
            pot.setItem(2, new ItemStack(Items.WHEAT, 20));
            pot.advance(level, 400 * 20);
            helper.assertValueEqual(pot.status(), PreparationStatus.OUTPUT_FULL, "com a saída cheia");
            assertServed(helper, pot, KitchenContent.HEARTY_STEW.get(), 16);
            helper.assertValueEqual(pot.getItem(0).getCount(), 12, "carnes que sobraram");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "No menu, o clique rápido leva tigelas e ingredientes aos espaços certos e traz o prato pronto")
    static void potMenu(DynamicTest test) {
        test.onGameTest(helper -> {
            PreparationBlockEntity pot = potOver(helper, lit(Blocks.CAMPFIRE, true));
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 2));
            player.getInventory().setItem(0, new ItemStack(Items.BOWL, 2));
            player.getInventory().setItem(1, new ItemStack(Items.COD));
            player.getInventory().setItem(2, new ItemStack(Items.POTATO));
            player.getInventory().setItem(3, new ItemStack(Items.BREAD));
            helper.useBlock(POT, player);
            helper.assertTrue(player.containerMenu instanceof PreparationMenu, "não abriu o menu");
            PreparationMenu menu = (PreparationMenu) player.containerMenu;
            int firstHotbarSlot = menu.slots.size() - 9;
            for (int slot = 0; slot < 4; slot++) {
                menu.quickMoveStack(player, firstHotbarSlot + slot);
            }
            helper.assertTrue(player.getInventory().isEmpty(), "sobrou algo no inventário");
            helper.assertTrue(pot.getItem(PreparationBlockEntity.CONTAINER_SLOT).is(Items.BOWL), "as tigelas não foram para o espaço delas");
            pot.advance(helper.getLevel(), 200);
            helper.assertTrue(Math.abs(menu.progress() - 0.5F) < 0.01F, "andamento: " + menu.progress());
            pot.advance(helper.getLevel(), 200);
            menu.quickMoveStack(player, PreparationBlockEntity.OUTPUT_SLOT);
            helper.assertValueEqual(player.getInventory().countItem(KitchenContent.HEARTY_STEW.get()), 2, "ensopados no inventário");
            helper.succeed();
        });
    }

    /** Temperatura do corpo depois de alguns minutos em um ambiente, partindo da normal. */
    private static double bodyAfter(GameTestPlayer player, double celsius) {
        BodyTemperature.set(player, BodyState.NORMAL);
        double temperature = 0;
        for (int second = 0; second < 240; second++) {
            temperature = BodyTemperature.update(player, celsius, ShelterState.NONE, 0, 1).temperature();
        }
        return temperature;
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O ensopado segura o frio e nutre três grupos, o suco gelado segura o calor, um anula o outro e a config desliga ambos")
    static void mealsWarmAndCool(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, FIRE);
            var duration = ServerConfig.INSTANCE.food.mealEffectDurationMultiplier;
            double cold = bodyAfter(player, -10);
            double heat = bodyAfter(player, 45);

            eat(player, KitchenContent.HEARTY_STEW);
            @Nullable MobEffectInstance warmth = player.getEffect(ModEffects.INTERNAL_WARMTH);
            helper.assertTrue(warmth != null && warmth.getAmplifier() == 1 && warmth.getDuration() == 480 * 20, "calor do ensopado: " + warmth);
            helper.assertTrue(bodyAfter(player, -10) > cold + 0.1, "o ensopado não aqueceu: " + bodyAfter(player, -10) + " contra " + cold);
            helper.assertTrue(Set.copyOf(Diet.groupsOf(new ItemStack(KitchenContent.HEARTY_STEW.get())))
                    .equals(Set.of(NutritionGroup.PROTEIN, NutritionGroup.VEGETABLE, NutritionGroup.GRAIN)), "grupos do ensopado");

            eat(player, KitchenContent.ICED_BERRY_JUICE);
            helper.assertTrue(player.hasEffect(ModEffects.INTERNAL_COOLING) && !player.hasEffect(ModEffects.INTERNAL_WARMTH), "o suco não trocou o efeito");
            helper.assertTrue(bodyAfter(player, 45) < heat - 0.1, "o suco não refrescou: " + bodyAfter(player, 45) + " contra " + heat);
            eat(player, KitchenContent.VEGETABLE_SOUP);
            helper.assertTrue(player.hasEffect(ModEffects.INTERNAL_WARMTH) && !player.hasEffect(ModEffects.INTERNAL_COOLING), "a sopa não trocou o efeito");

            player.removeAllEffects();
            try {
                duration.set(0.0);
                eat(player, KitchenContent.BONE_BROTH);
                helper.assertFalse(player.hasEffect(ModEffects.INTERNAL_WARMTH), "efeito com a config em zero");
            } finally {
                duration.set(1.0);
            }
            ItemStack spoiled = new ItemStack(KitchenContent.HEARTY_STEW.get());
            spoiled.set(FoodStacks.FRESHNESS.get(), Freshness.ofAge(30 * DAY, Freshness.NORMAL_RATE, SpoilageClock.now(helper.getLevel())));
            EventHooks.onItemUseFinish(player, spoiled, 0, ItemStack.EMPTY);
            helper.assertFalse(player.hasEffect(ModEffects.INTERNAL_WARMTH), "ensopado estragado aqueceu");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O barril fermenta conservas, sidra e hidromel em um, dois e três dias, e as garrafas do mel voltam")
    static void barrelFerments(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            PreparationBlockEntity barrel = place(helper, FIRE, KitchenContent.FERMENTATION_BARREL.get());
            fill(barrel, new ItemStack(KitchenContent.PRESERVE_JAR.get(), 2), Items.CARROT, Items.BEETROOT, Items.POTATO, FoodContent.SALT);
            barrel.advance(level, DAY - 1);
            helper.assertTrue(barrel.getItem(PreparationBlockEntity.OUTPUT_SLOT).isEmpty(), "conserva antes de um dia");
            barrel.advance(level, 1);
            assertServed(helper, barrel, KitchenContent.PICKLED_VEGETABLES.get(), 2);

            fill(barrel, new ItemStack(Items.GLASS_BOTTLE, 2), Items.APPLE, Items.SUGAR);
            barrel.setItem(0, new ItemStack(Items.APPLE, 3));
            barrel.advance(level, 2 * DAY);
            assertServed(helper, barrel, KitchenContent.CIDER.get(), 2);

            fill(barrel, new ItemStack(Items.GLASS_BOTTLE, 2), Items.HONEY_BOTTLE, Items.HONEY_BOTTLE);
            barrel.advance(level, 3 * DAY);
            assertServed(helper, barrel, KitchenContent.MEAD.get(), 2);
            ItemStack bottles = barrel.getItem(PreparationBlockEntity.CONTAINER_SLOT);
            helper.assertTrue(bottles.is(Items.GLASS_BOTTLE) && bottles.getCount() == 2, "garrafas do mel: " + bottles);

            fill(barrel, new ItemStack(Items.BOWL, 2), Items.BEEF, Items.CARROT, Items.WHEAT);
            barrel.advance(level, 3 * DAY);
            helper.assertValueEqual(barrel.status(), PreparationStatus.NO_RECIPE, "ensopado no barril");
            helper.succeed();
        });
    }

    /** Regrava o bloco como se o chunk tivesse sido salvo há um tempo. */
    private static void rewind(ExtendedGameTestHelper helper, PreparationBlockEntity block, long ticks) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = block.saveWithoutMetadata(registries);
        saved.putLong("last_update", helper.getLevel().getGameTime() - ticks);
        block.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
    }

    @GameTest(timeoutTicks = 200)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Um dia com o chunk descarregado conta para o barril, mas não para a panela, que precisa de alguém por perto")
    static void onlyTheBarrelCatchesUp(DynamicTest test) {
        test.onGameTest(helper -> {
            PreparationBlockEntity pot = potOver(helper, lit(Blocks.CAMPFIRE, true));
            fill(pot, new ItemStack(Items.BOWL, 2), Items.BEEF, Items.CARROT, Items.WHEAT);
            PreparationBlockEntity barrel = place(helper, new BlockPos(1, 1, 1), KitchenContent.FERMENTATION_BARREL.get());
            fill(barrel, new ItemStack(KitchenContent.PRESERVE_JAR.get(), 2), Items.CARROT, Items.CARROT, Items.CARROT, FoodContent.SALT);
            helper.startSequence()
                    .thenIdle(20)
                    .thenExecute(() -> {
                        rewind(helper, pot, DAY);
                        rewind(helper, barrel, DAY);
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        assertServed(helper, barrel, KitchenContent.PICKLED_VEGETABLES.get(), 2);
                        helper.assertTrue(pot.getItem(PreparationBlockEntity.OUTPUT_SLOT).isEmpty(), "a panela cozinhou sozinha");
                        helper.assertValueEqual(pot.status(), PreparationStatus.WORKING, "estado da panela");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 400)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Funis abastecem o barril por cima e tiram só o que está pronto por baixo, e quebrá-lo devolve o conteúdo")
    static void barrelWorksWithHoppers(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.setBlock(FIRE, Blocks.HOPPER);
            PreparationBlockEntity barrel = place(helper, POT, KitchenContent.FERMENTATION_BARREL.get());
            helper.setBlock(POT.above(), Blocks.HOPPER);
            HopperBlockEntity below = helper.getBlockEntity(FIRE, HopperBlockEntity.class);
            HopperBlockEntity above = helper.getBlockEntity(POT.above(), HopperBlockEntity.class);
            above.setItem(0, new ItemStack(Items.CARROT, 3));
            above.setItem(1, new ItemStack(KitchenContent.PRESERVE_JAR.get(), 3));
            above.setItem(2, new ItemStack(FoodContent.SALT.get()));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(above.isEmpty(), "o funil de cima não esvaziou"))
                    .thenExecute(() -> {
                        helper.assertTrue(barrel.getItem(PreparationBlockEntity.CONTAINER_SLOT).is(KitchenContent.PRESERVE_JAR), "potes fora do lugar");
                        helper.assertTrue(below.isEmpty(), "tirou ingredientes");
                        barrel.advance(helper.getLevel(), DAY);
                    })
                    .thenWaitUntil(() -> helper.assertValueEqual(below.countItem(KitchenContent.PICKLED_VEGETABLES.get()), 2, "conservas no funil"))
                    .thenExecute(() -> {
                        helper.getLevel().destroyBlock(helper.absolutePos(POT), true);
                        List<ItemStack> dropped = helper.getEntities(EntityTypes.ITEM, POT, 3).stream().map(entity -> entity.getItem()).toList();
                        helper.assertTrue(dropped.stream().anyMatch(stack -> stack.is(KitchenContent.FERMENTATION_BARREL_ITEM)), "não soltou o barril: " + dropped);
                        helper.assertTrue(dropped.stream().anyMatch(stack -> stack.is(KitchenContent.PRESERVE_JAR)), "não soltou o pote: " + dropped);
                    })
                    .thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "As conservas duram um ano do calendário, e a comida fresca da mesma idade já estragou")
    static void preservesOutlastFreshFood(DynamicTest test) {
        test.onGameTest(helper -> {
            long now = SpoilageClock.now(helper.getLevel());
            long year = ServerConfig.INSTANCE.season.daysPerSeason.getAsInt() * 4L * DAY;
            Freshness halfYear = Freshness.ofAge(year / 2, Freshness.NORMAL_RATE, now);
            for (var preserve : KitchenContent.preserves()) {
                ItemStack jar = new ItemStack(preserve.get());
                helper.assertValueEqual(FoodStacks.shelfLife(jar), year, "validade de " + jar);
                jar.set(FoodStacks.FRESHNESS.get(), halfYear);
                double remaining = FoodStacks.remaining(jar, now);
                helper.assertTrue(Math.abs(remaining - 0.5) < 0.01, jar + " depois de meio ano: " + remaining);
                jar.set(FoodStacks.FRESHNESS.get(), Freshness.ofAge(year + 2000, Freshness.NORMAL_RATE, now));
                helper.assertTrue(FoodStacks.isSpoiled(jar, now), jar + " dura mais de um ano");
            }
            for (Item fresh : List.of(Items.CARROT, Items.APPLE, Items.SWEET_BERRIES, KitchenContent.HEARTY_STEW.get())) {
                ItemStack stack = new ItemStack(fresh);
                stack.set(FoodStacks.FRESHNESS.get(), halfYear);
                helper.assertTrue(FoodStacks.isSpoiled(stack, now), stack + " ainda fresco depois de meio ano");
            }
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Os fazendeiros podem pedir cada uma das conservas no inverno")
    static void farmersBuyPreserves(DynamicTest test) {
        test.onGameTest(helper -> {
            var sets = helper.getLevel().registryAccess().lookupOrThrow(Registries.TRADE_SET);
            Set<String> trades = sets.getOrThrow(SeasonalTrades.WINTER).value().trades().stream()
                    .map(trade -> trade.unwrapKey().orElseThrow().identifier().getPath()).collect(Collectors.toSet());
            KitchenContent.preserves().forEach(preserve -> helper.assertTrue(trades.contains("farmer/winter/" + preserve.getId().getPath()),
                    "ninguém compra " + preserve.getId()));
            helper.succeed();
        });
    }
}
