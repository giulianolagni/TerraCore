package com.terracore.gametest;

import com.terracore.config.ServerConfig;
import com.terracore.core.ModEffects;
import com.terracore.food.Diet;
import com.terracore.food.FoodContent;
import com.terracore.food.FoodStacks;
import com.terracore.food.FoodStorage;
import com.terracore.food.Freshness;
import com.terracore.food.IceboxBlock;
import com.terracore.food.ImprovedSmokerBlock;
import com.terracore.food.Nutrition;
import com.terracore.food.SpoilageClock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Blocos de conservação, porão, refeições e inventário. */
@ForEachTest(idPrefix = "food_", groups = "food")
public final class FoodGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);

    private FoodGameTests() {
    }

    private static Container container(ExtendedGameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, BaseContainerBlockEntity.class);
    }

    private static int count(Container container, Item item) {
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            count += container.getItem(slot).is(item) ? container.getItem(slot).getCount() : 0;
        }
        return count;
    }

    private static ItemStack find(Container container, Item item) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).is(item)) {
                return container.getItem(slot);
            }
        }
        return ItemStack.EMPTY;
    }

    private static int rate(ItemStack stack) {
        Freshness freshness = stack.get(FoodStacks.FRESHNESS.get());
        return freshness == null ? -1 : freshness.rate();
    }

    /** Alimento com a idade dada, em dias. */
    private static ItemStack aged(ExtendedGameTestHelper helper, Item item, int count, double days) {
        ItemStack stack = new ItemStack(item, count);
        stack.set(FoodStacks.FRESHNESS.get(), Freshness.ofAge((long) (days * 24000), Freshness.NORMAL_RATE, SpoilageClock.now(helper.getLevel())));
        return stack;
    }

    private static void eat(GameTestPlayer player, ItemStack stack) {
        EventHooks.onItemUseFinish(player, stack, 0, ItemStack.EMPTY);
    }

    @GameTest(timeoutTicks = 1000)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O barril de salga cura oito carnes por sal, ignora vegetais e a carne salgada dura mais")
    static void saltingBarrel(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.setBlock(CENTER, FoodContent.SALTING_BARREL.get());
            Container barrel = container(helper, CENTER);
            barrel.setItem(0, new ItemStack(Items.BEEF, 12));
            barrel.setItem(1, new ItemStack(FoodContent.SALT.get(), 3));
            barrel.setItem(2, new ItemStack(Items.CARROT, 5));
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
                            ItemStack stack = barrel.getItem(slot);
                            helper.assertTrue(!stack.is(Items.BEEF) || FoodStacks.preservation(stack).salted(), "ainda há carne sem sal");
                        }
                    })
                    .thenExecute(() -> {
                        helper.assertValueEqual(count(barrel, Items.BEEF), 12, "carnes");
                        helper.assertValueEqual(count(barrel, FoodContent.SALT.get()), 1, "sal restante");
                        ItemStack carrot = find(barrel, Items.CARROT);
                        helper.assertFalse(FoodStacks.preservation(carrot).salted(), "salgou vegetal");
                        helper.assertTrue(rate(find(barrel, Items.BEEF)) < rate(carrot), "o sal não conservou");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 1000)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O defumador acende com lenha, assa e defuma a carne crua e apaga sem trabalho")
    static void improvedSmoker(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.setBlock(CENTER, FoodContent.IMPROVED_SMOKER.get());
            Container smoker = container(helper, CENTER);
            smoker.setItem(0, new ItemStack(Items.PORKCHOP, 3));
            helper.startSequence()
                    .thenIdle(60)
                    .thenExecute(() -> {
                        helper.assertFalse(helper.getBlockState(CENTER).getValue(ImprovedSmokerBlock.LIT), "acendeu sem combustível");
                        smoker.setItem(1, new ItemStack(Items.OAK_LOG, 1));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(CENTER).getValue(ImprovedSmokerBlock.LIT), "não acendeu"))
                    .thenWaitUntil(() -> helper.assertValueEqual(count(smoker, Items.COOKED_PORKCHOP), 3, "costeletas defumadas"))
                    .thenExecute(() -> {
                        helper.assertTrue(FoodStacks.preservation(find(smoker, Items.COOKED_PORKCHOP)).smoked(), "não defumou");
                        helper.assertValueEqual(count(smoker, Items.PORKCHOP) + count(smoker, Items.OAK_LOG), 0, "sobras");
                    })
                    .thenWaitUntil(() -> helper.assertFalse(helper.getBlockState(CENTER).getValue(ImprovedSmokerBlock.LIT), "não apagou"))
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 1000, batch = "food_icebox")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Com gelo a comida não envelhece; quando ele acaba, ela volta a estragar")
    static void icebox(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            var clocks = level.getServer().clockManager();
            var clock = level.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
            long originalTime = level.getOverworldClockTime();
            helper.addEndListener(success -> clocks.setTotalTicks(clock, originalTime));

            helper.setBlock(CENTER, FoodContent.ICEBOX.get());
            Container icebox = container(helper, CENTER);
            icebox.setItem(0, new ItemStack(Items.BEEF, 4));
            icebox.setItem(1, new ItemStack(Items.ICE, 2));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertValueEqual(rate(icebox.getItem(0)), 0, "ritmo no gelo"))
                    .thenExecute(() -> {
                        helper.assertTrue(helper.getBlockState(CENTER).getValue(IceboxBlock.COLD), "não ficou fria");
                        helper.assertFalse(icebox.canTakeItem(icebox, 0, icebox.getItem(0)), "um funil tiraria comida parada no tempo");
                        clocks.addTicks(clock, 20000);
                    })
                    .thenIdle(45)
                    .thenExecute(() -> {
                        helper.assertTrue(FoodStacks.remaining(icebox.getItem(0), SpoilageClock.now(level)) > 0.95, "envelheceu no gelo");
                        helper.assertTrue(count(icebox, Items.ICE) < 2, "o gelo não derreteu");
                        clocks.addTicks(clock, 24000);
                    })
                    .thenIdle(45)
                    .thenExecute(() -> clocks.addTicks(clock, 24000))
                    .thenIdle(45)
                    .thenExecute(() -> clocks.addTicks(clock, 24000))
                    .thenIdle(45)
                    .thenExecute(() -> {
                        helper.assertValueEqual(count(icebox, Items.ICE), 0, "gelo restante");
                        helper.assertFalse(helper.getBlockState(CENTER).getValue(IceboxBlock.COLD), "fria sem gelo");
                        double remaining = FoodStacks.remaining(icebox.getItem(0), SpoilageClock.now(level));
                        helper.assertTrue(icebox.getItem(0).is(Items.BEEF) && remaining < 0.95, "não voltou a envelhecer: " + remaining);
                    })
                    .thenSucceed();
        });
    }

    @GameTest(batch = "food_cellar")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Um baú enterrado e escuro conserva muito mais que o mesmo baú na superfície")
    static void cellar(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            BlockPos buried = helper.absolutePos(new BlockPos(4, -3, 4));
            var previous = level.getBlockState(buried);
            var minDepth = ServerConfig.INSTANCE.food.cellarMinDepth;
            helper.setBlock(CENTER, Blocks.CHEST);
            level.setBlockAndUpdate(buried, Blocks.CHEST.defaultBlockState());
            minDepth.set(1);
            try {
                Container surface = container(helper, CENTER);
                var underground = (Container) level.getBlockEntity(buried);
                surface.setItem(0, new ItemStack(Items.BREAD));
                underground.setItem(0, new ItemStack(Items.BREAD));
                long now = SpoilageClock.now(level);
                FoodStorage.Place cellar = FoodStorage.placeAt(level, buried);
                helper.assertTrue(cellar.cellar(), "o baú enterrado não contou como porão");
                helper.assertFalse(FoodStorage.placeAt(level, helper.absolutePos(CENTER)).cellar(), "a superfície contou como porão");
                FoodStorage.refresh(surface, FoodStorage.placeAt(level, helper.absolutePos(CENTER)), now);
                FoodStorage.refresh(underground, cellar, now);
                helper.assertTrue(rate(underground.getItem(0)) * 2 < rate(surface.getItem(0)),
                        rate(underground.getItem(0)) + " no porão, " + rate(surface.getItem(0)) + " na superfície");
                underground.clearContent();
            } finally {
                minDepth.set(minDepth.getDefault());
                level.setBlockAndUpdate(buried, previous);
            }
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Ao abrir um baú duplo, o que venceu vira comida estragada e o resto passa ao ritmo do lugar")
    static void openingADoubleChest(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            var left = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.LEFT);
            var right = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.RIGHT);
            helper.setBlock(CENTER, left);
            helper.setBlock(CENTER.east(), right);
            container(helper, CENTER).setItem(0, aged(helper, Items.COD, 3, 30));
            container(helper, CENTER.east()).setItem(0, new ItemStack(Items.APPLE, 2));
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER.south(2));
            player.openMenu(helper.getBlockState(CENTER).getMenuProvider(level, helper.absolutePos(CENTER)));
            helper.assertValueEqual(player.containerMenu.slots.size(), 54 + 36, "espaços do baú duplo");
            helper.assertValueEqual(count(container(helper, CENTER), FoodContent.SPOILED_FOOD.get()), 3, "comida estragada");
            helper.assertTrue(rate(container(helper, CENTER.east()).getItem(0)) > 0, "a outra metade não foi atualizada");
            player.closeContainer();
            helper.succeed();
        });
    }

    @GameTest(timeoutTicks = 400)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Comida recolhida do chão se junta à parecida, e a vencida estraga na mochila")
    static void inventory(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            player.getInventory().setItem(0, aged(helper, Items.BEEF, 4, 0.2));
            player.getInventory().setItem(9, aged(helper, Items.COD, 2, 10));
            helper.spawnItem(Items.BEEF, CENTER);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertValueEqual(player.getInventory().getItem(0).getCount(), 5, "carnes na mesma pilha"))
                    .thenWaitUntil(() -> helper.assertTrue(player.getInventory().getItem(9).is(FoodContent.SPOILED_FOOD), "o peixe vencido não estragou"))
                    .thenSucceed();
        });
    }

    @GameTest(batch = "food_meals")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Comida estragada faz mal só com a opção ligada; dieta variada dá o bônus e nunca pune")
    static void meals(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            var config = ServerConfig.INSTANCE.food;
            config.spoiledFoodEffectsEnabled.set(false);
            try {
                eat(player, aged(helper, Items.BEEF, 1, 30));
                helper.assertFalse(player.hasEffect(MobEffects.HUNGER), "a opção não valeu");
            } finally {
                config.spoiledFoodEffectsEnabled.set(true);
            }
            eat(player, aged(helper, Items.BEEF, 1, 30));
            helper.assertTrue(player.hasEffect(MobEffects.HUNGER), "comida estragada não fez mal");
            helper.assertValueEqual(Diet.of(player), Nutrition.EMPTY, "nutrição de comida estragada");

            Diet.update(player, 1);
            helper.assertFalse(player.hasEffect(ModEffects.NOURISHED), "bônus sem dieta");
            for (int i = 0; i < 2; i++) {
                eat(player, new ItemStack(Items.COOKED_BEEF));
                eat(player, new ItemStack(Items.BAKED_POTATO));
                eat(player, new ItemStack(Items.BREAD));
                eat(player, new ItemStack(Items.APPLE));
                eat(player, new ItemStack(Items.APPLE));
            }
            helper.assertValueEqual(Diet.of(player).tier(), 3, "nível da dieta " + Diet.of(player));
            Diet.update(player, 1);
            helper.assertTrue(player.hasEffect(ModEffects.NOURISHED), "sem o bônus da dieta");
            helper.assertTrue(Diet.thermalTolerance(player) > 0, "sem resistência térmica");

            config.enabled.set(false);
            try {
                Diet.update(player, 1);
                helper.assertFalse(player.hasEffect(ModEffects.NOURISHED), "bônus com o módulo desligado");
            } finally {
                config.enabled.set(true);
            }
            helper.succeed();
        });
    }

    @GameTest(timeoutTicks = 400)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "No calor do deserto, a comida no barril térmico estraga bem mais devagar que no baú")
    static void thermalBarrel(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            BlockPos chestPos = CENTER.east(2);
            helper.setBlock(CENTER, FoodContent.THERMAL_BARREL.get());
            helper.setBlock(chestPos, Blocks.CHEST);
            Container barrel = container(helper, CENTER);
            Container chest = container(helper, chestPos);
            barrel.setItem(0, new ItemStack(Items.BEEF));
            chest.setItem(0, new ItemStack(Items.BEEF));
            BlockPos absolute = helper.absolutePos(chestPos);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(rate(barrel.getItem(0)) > 0, "o barril não atualizou a comida"))
                    .thenExecute(() -> {
                        FoodStorage.refresh(chest, FoodStorage.placeAt(level, absolute), SpoilageClock.now(level));
                        int inBarrel = rate(barrel.getItem(0));
                        int inChest = rate(chest.getItem(0));
                        helper.assertTrue(inBarrel * 2 < inChest, "ritmo no barril " + inBarrel + ", no baú " + inChest);
                    })
                    .thenSucceed();
        });
    }
}
