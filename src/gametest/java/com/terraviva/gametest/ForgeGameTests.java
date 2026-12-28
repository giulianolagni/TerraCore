package com.terraviva.gametest;

import com.terraviva.config.ServerConfig;
import com.terraviva.forge.ForgeBlock;
import com.terraviva.forge.ForgeContent;
import com.terraviva.forge.ForgeMath;
import com.terraviva.forge.HotMetal;
import com.terraviva.forge.MetalHeat;
import com.terraviva.forge.Sharpness;
import com.terraviva.forge.Tempering;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Rebolo, forja, têmpera e o efeito deles sobre as ferramentas. */
@ForEachTest(idPrefix = "forge_", groups = "forge")
public final class ForgeGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos STATION = new BlockPos(4, 1, 4);
    private static final BlockPos STANDING = new BlockPos(4, 1, 2);
    /** Maior que a pausa entre duas passadas no rebolo ou nas brasas. */
    private static final int STROKE_TICKS = 12;
    private static final float IRON_SWORD_DAMAGE = 6;

    private ForgeGameTests() {
    }

    private static <T> void restoreAtEnd(ExtendedGameTestHelper helper, ModConfigSpec.ConfigValue<T> value) {
        T original = value.get();
        helper.addEndListener(success -> value.set(original));
    }

    private static GameTestPlayer playerHolding(ExtendedGameTestHelper helper, ItemStack stack) {
        GameTestPlayer player = TestPlayers.survivalAt(helper, STANDING);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return player;
    }

    private static ItemStack hot(ExtendedGameTestHelper helper, Item item, float celsius) {
        ItemStack stack = new ItemStack(item);
        stack.set(ForgeContent.METAL_HEAT.get(), new MetalHeat(celsius, helper.getLevel().getGameTime()));
        return stack;
    }

    private static void assertClose(ExtendedGameTestHelper helper, double value, double expected, double tolerance, String what) {
        helper.assertTrue(Math.abs(value - expected) <= tolerance, what + ": esperado " + expected + ", obtido " + value);
    }

    @GameTest(timeoutTicks = 200)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Quatro passadas no rebolo dão o fio máximo, que aumenta de verdade o dano, e depois disso nada mais é gasto")
    static void sharpening(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.setBlock(STATION, ForgeContent.SHARPENING_WHEEL.get());
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            GameTestPlayer player = playerHolding(helper, sword);
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> assertClose(helper, player.getAttributeValue(Attributes.ATTACK_DAMAGE), IRON_SWORD_DAMAGE, 0.01, "dano sem fio"))
                    .thenExecute(() -> helper.useBlock(STATION, player))
                    .thenExecute(() -> {
                        helper.assertValueEqual(Sharpness.of(sword).edge(), 32, "fio depois de uma passada");
                        helper.useBlock(STATION, player);
                        helper.assertValueEqual(Sharpness.of(sword).edge(), 32, "fio com a pausa entre passadas em curso");
                    })
                    .thenIdle(STROKE_TICKS).thenExecute(() -> helper.useBlock(STATION, player))
                    .thenIdle(STROKE_TICKS).thenExecute(() -> helper.useBlock(STATION, player))
                    .thenIdle(STROKE_TICKS).thenExecute(() -> helper.useBlock(STATION, player))
                    .thenIdle(STROKE_TICKS).thenExecute(() -> helper.useBlock(STATION, player))
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertValueEqual(Sharpness.of(sword).edge(), ForgeMath.edgeCapacity(sword.getMaxDamage()), "fio máximo");
                        helper.assertValueEqual(sword.getDamageValue(), 4, "desgaste das passadas");
                        assertClose(helper, player.getAttributeValue(Attributes.ATTACK_DAMAGE), IRON_SWORD_DAMAGE * 1.15, 0.01, "dano com fio");
                    })
                    .thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O rebolo não quebra uma ferramenta no fim da vida e ignora o que não tem lâmina")
    static void sharpeningNeverBreaks(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.setBlock(STATION, ForgeContent.SHARPENING_WHEEL.get());
            ItemStack axe = new ItemStack(Items.IRON_AXE);
            axe.setDamageValue(axe.getMaxDamage() - 1);
            GameTestPlayer player = playerHolding(helper, axe);
            helper.useBlock(STATION, player);
            helper.assertTrue(player.getMainHandItem().is(Items.IRON_AXE), "o machado quebrou");
            helper.assertTrue(axe.has(ForgeContent.SHARPNESS.get()), "o machado não foi afiado");
            ItemStack stick = new ItemStack(Items.STICK);
            player.setItemInHand(InteractionHand.MAIN_HAND, stick);
            helper.useBlock(STATION, player);
            helper.assertFalse(stick.has(ForgeContent.SHARPNESS.get()), "afiou um graveto");
            helper.succeed();
        });
    }

    @GameTest(batch = "forge_wear")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Cada uso gasta o fio até ele sumir junto com o bônus; com o multiplicador em 0 ele é permanente")
    static void edgeWearsWithUse(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.forge;
            restoreAtEnd(helper, config.sharpnessWearMultiplier);
            restoreAtEnd(helper, config.qualityMultiplier);
            restoreAtEnd(helper, config.enabled);
            var stone = Blocks.STONE.defaultBlockState();
            ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
            GameTestPlayer player = playerHolding(helper, pickaxe);
            float plain = player.getDestroySpeed(stone, helper.absolutePos(STATION));
            float plainOnWool = player.getDestroySpeed(Blocks.WOOL.white().defaultBlockState(), helper.absolutePos(STATION));

            pickaxe.set(ForgeContent.SHARPNESS.get(), new Sharpness(ForgeMath.edgeCapacity(pickaxe.getMaxDamage())));
            assertClose(helper, player.getDestroySpeed(stone, helper.absolutePos(STATION)), plain * 1.2, 0.01, "mineração com fio");
            assertClose(helper, player.getDestroySpeed(Blocks.WOOL.white().defaultBlockState(), helper.absolutePos(STATION)), plainOnWool, 0.01, "mineração do que a picareta não serve");
            config.qualityMultiplier.set(2.0);
            assertClose(helper, player.getDestroySpeed(stone, helper.absolutePos(STATION)), plain * 1.4, 0.01, "mineração com o multiplicador em 2");
            config.qualityMultiplier.set(1.0);
            config.enabled.set(false);
            assertClose(helper, player.getDestroySpeed(stone, helper.absolutePos(STATION)), plain, 0.01, "mineração com o módulo desligado");
            config.enabled.set(true);

            pickaxe.set(ForgeContent.SHARPNESS.get(), new Sharpness(3));
            config.sharpnessWearMultiplier.set(0.0);
            pickaxe.hurtAndBreak(1, helper.getLevel(), player, item -> { });
            helper.assertValueEqual(Sharpness.of(pickaxe).edge(), 3, "fio com o desgaste em 0");
            config.sharpnessWearMultiplier.set(1.0);
            for (int edge = 2; edge >= 0; edge--) {
                pickaxe.hurtAndBreak(1, helper.getLevel(), player, item -> { });
                helper.assertValueEqual(Sharpness.of(pickaxe).edge(), edge, "fio restante");
            }
            helper.assertFalse(pickaxe.has(ForgeContent.SHARPNESS.get()), "o componente continuou na ferramenta cega");
            helper.assertValueEqual(pickaxe.getDamageValue(), 4, "desgaste comum");
            assertClose(helper, player.getDestroySpeed(stone, helper.absolutePos(STATION)), plain, 0.01, "mineração sem fio");
            helper.succeed();
        });
    }

    @GameTest(timeoutTicks = 200)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A forja só aquece acesa; quatro passadas nas brasas deixam a picareta pronta para a água, que a tempera")
    static void heatingAndQuenching(DynamicTest test) {
        test.onGameTest(helper -> {
            BlockPos cauldron = STATION.east(2);
            helper.setBlock(STATION, ForgeContent.FORGE.get());
            helper.setBlock(cauldron, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
            ItemStack coal = new ItemStack(Items.COAL, 2);
            GameTestPlayer player = playerHolding(helper, pickaxe);
            helper.useBlock(STATION, player);
            helper.assertFalse(pickaxe.has(ForgeContent.METAL_HEAT.get()), "a forja apagada aqueceu o metal");
            helper.useBlock(cauldron, player);
            helper.assertValueEqual(helper.getBlockState(cauldron).getValue(LayeredCauldronBlock.LEVEL), 3, "água depois de mergulhar metal frio");

            player.setItemInHand(InteractionHand.MAIN_HAND, coal);
            helper.useBlock(STATION, player);
            helper.assertTrue(helper.getBlockState(STATION).getValue(ForgeBlock.LIT), "a forja não acendeu");
            helper.assertValueEqual(coal.getCount(), 1, "carvão restante");
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.LEATHER));
            player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);

            var sequence = helper.startSequence();
            for (int stroke = 0; stroke < 4; stroke++) {
                sequence.thenIdle(STROKE_TICKS).thenExecute(() -> helper.useBlock(STATION, player));
            }
            sequence.thenExecute(() -> {
                float celsius = MetalHeat.celsius(pickaxe, helper.getLevel().getGameTime());
                helper.assertTrue(celsius >= ForgeMath.QUENCH_CELSIUS, "quatro passadas só levaram o metal a " + celsius);
            }).thenIdle(STROKE_TICKS).thenExecute(() -> {
                helper.useBlock(cauldron, player);
                helper.assertTrue(pickaxe.get(ForgeContent.TEMPERING.get()) == Tempering.WATER, "têmpera: " + pickaxe.get(ForgeContent.TEMPERING.get()));
                helper.assertFalse(pickaxe.has(ForgeContent.METAL_HEAT.get()), "o metal continuou quente");
                helper.assertValueEqual(helper.getBlockState(cauldron).getValue(LayeredCauldronBlock.LEVEL), 2, "água restante");
            }).thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O óleo enche um caldeirão vazio, tempera no lugar da água, volta para o frasco e metal morno não é temperado")
    static void oilCauldron(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.setBlock(STATION, Blocks.CAULDRON);
            GameTestPlayer player = playerHolding(helper, new ItemStack(ForgeContent.QUENCHING_OIL.get()));
            helper.useBlock(STATION, player);
            helper.assertBlockPresent(ForgeContent.OIL_CAULDRON.get(), STATION);
            helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "o frasco vazio não voltou");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ForgeContent.QUENCHING_OIL.get()));
            helper.useBlock(STATION, player);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ForgeContent.QUENCHING_OIL.get()));
            helper.useBlock(STATION, player);
            helper.assertValueEqual(helper.getBlockState(STATION).getValue(LayeredCauldronBlock.LEVEL), 3, "óleo no caldeirão");

            ItemStack sword = hot(helper, Items.IRON_SWORD, 900);
            sword.set(ForgeContent.TEMPERING.get(), Tempering.WATER);
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);
            helper.useBlock(STATION, player);
            helper.assertTrue(sword.get(ForgeContent.TEMPERING.get()) == Tempering.OIL, "têmpera: " + sword.get(ForgeContent.TEMPERING.get()));

            ItemStack warm = hot(helper, Items.IRON_AXE, 500);
            player.setItemInHand(InteractionHand.MAIN_HAND, warm);
            helper.useBlock(STATION, player);
            helper.assertFalse(warm.has(ForgeContent.TEMPERING.get()), "metal morno foi temperado");
            helper.assertFalse(warm.has(ForgeContent.METAL_HEAT.get()), "o metal morno não esfriou");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
            helper.useBlock(STATION, player);
            helper.assertTrue(player.getMainHandItem().is(ForgeContent.QUENCHING_OIL), "o frasco não recolheu o óleo");
            helper.assertBlockPresent(Blocks.CAULDRON, STATION);
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A têmpera em óleo faz a ferramenta durar uns 35% a mais, e a em água, uns 15%")
    static void temperedToolsLastLonger(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = playerHolding(helper, ItemStack.EMPTY);
            for (Tempering tempering : Tempering.values()) {
                int uses = 0;
                int tools = 40;
                for (int i = 0; i < tools; i++) {
                    ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
                    tool.set(ForgeContent.TEMPERING.get(), tempering);
                    while (!tool.isEmpty()) {
                        tool.hurtAndBreak(1, helper.getLevel(), player, item -> { });
                        uses++;
                    }
                }
                double lifetime = (double) uses / tools / new ItemStack(Items.IRON_PICKAXE).getMaxDamage();
                assertClose(helper, lifetime, 1 + tempering.durability(), 0.05, "vida útil com têmpera em " + tempering.getSerializedName());
            }
            helper.succeed();
        });
    }

    @GameTest(batch = "forge_burns")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Metal em brasa queima a mão nua, mas não com couro na outra mão, frio ou com a opção desligada")
    static void hotMetalBurns(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.forge;
            restoreAtEnd(helper, config.hotItemBurnsEnabled);
            GameTestPlayer player = playerHolding(helper, hot(helper, Items.IRON_SWORD, 900));
            // Quem acabou de entrar no mundo fica protegido por alguns segundos.
            player.connection.markClientLoaded();
            float full = player.getMaxHealth();
            player.setHealth(full);
            config.hotItemBurnsEnabled.set(false);
            HotMetal.update(player);
            helper.assertValueEqual(player.getHealth(), full, "vida com a opção desligada");
            config.hotItemBurnsEnabled.set(true);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.LEATHER));
            HotMetal.update(player);
            helper.assertValueEqual(player.getHealth(), full, "vida com couro na mão");
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            ItemStack cold = hot(helper, Items.IRON_SWORD, 40);
            player.setItemInHand(InteractionHand.MAIN_HAND, cold);
            HotMetal.update(player);
            helper.assertValueEqual(player.getHealth(), full, "vida com metal frio");
            helper.assertFalse(cold.has(ForgeContent.METAL_HEAT.get()), "o metal frio guardou o calor");

            player.setItemInHand(InteractionHand.MAIN_HAND, hot(helper, Items.IRON_SWORD, 900));
            HotMetal.update(player);
            helper.assertTrue(player.getHealth() < full, "a brasa não queimou");
            helper.succeed();
        });
    }

    @GameTest(timeoutTicks = 400, batch = "forge_fuel")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O carvão acaba no ritmo do multiplicador de consumo e a forja se apaga; em 0 ele não acaba")
    static void fuelRunsOut(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.forge;
            restoreAtEnd(helper, config.fuelConsumptionMultiplier);
            config.fuelConsumptionMultiplier.set(0.0);
            helper.setBlock(STATION, ForgeContent.FORGE.get());
            ItemStack coal = new ItemStack(Items.CHARCOAL, 9);
            GameTestPlayer player = playerHolding(helper, coal);
            for (int i = 0; i < 6; i++) {
                helper.useBlock(STATION, player);
            }
            helper.assertValueEqual(coal.getCount(), 5, "carvões depois de encher a forja");
            helper.setBlock(STATION, Blocks.AIR);
            helper.setBlock(STATION, ForgeContent.FORGE.get());
            helper.useBlock(STATION, player);
            helper.startSequence()
                    .thenIdle(50)
                    .thenExecute(() -> {
                        helper.assertTrue(helper.getBlockState(STATION).getValue(ForgeBlock.LIT), "apagou sem consumir");
                        config.fuelConsumptionMultiplier.set(10.0);
                    })
                    .thenIdle(150)
                    .thenExecute(() -> helper.assertTrue(helper.getBlockState(STATION).getValue(ForgeBlock.LIT), "apagou cedo demais"))
                    .thenIdle(15)
                    .thenExecute(() -> helper.assertFalse(helper.getBlockState(STATION).getValue(ForgeBlock.LIT), "não apagou"))
                    .thenSucceed();
        });
    }

    @GameTest(batch = "forge_disabled")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Com o módulo desligado, rebolo, forja e caldeirão não alteram as ferramentas")
    static void disabledModuleDoesNothing(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.forge;
            restoreAtEnd(helper, config.enabled);
            config.enabled.set(false);
            helper.setBlock(STATION, ForgeContent.SHARPENING_WHEEL.get());
            helper.setBlock(STATION.east(), ForgeContent.FORGE.get().defaultBlockState().setValue(ForgeBlock.LIT, true));
            helper.setBlock(STATION.west(), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            ItemStack sword = hot(helper, Items.IRON_SWORD, 900);
            MetalHeat before = sword.get(ForgeContent.METAL_HEAT.get());
            GameTestPlayer player = playerHolding(helper, sword);
            for (BlockPos pos : List.of(STATION, STATION.east(), STATION.west())) {
                helper.useBlock(pos, player);
            }
            helper.assertFalse(sword.has(ForgeContent.SHARPNESS.get()) || sword.has(ForgeContent.TEMPERING.get()), "a espada mudou");
            helper.assertTrue(Objects.equals(sword.get(ForgeContent.METAL_HEAT.get()), before), "o calor mudou");
            helper.succeed();
        });
    }
}
