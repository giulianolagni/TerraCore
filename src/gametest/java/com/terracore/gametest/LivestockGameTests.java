package com.terracore.gametest;

import static com.terracore.gametest.DisasterGameTests.comparator;
import static com.terracore.gametest.DisasterGameTests.floor;
import static com.terracore.gametest.DisasterGameTests.restoreWorldAtEnd;
import static com.terracore.gametest.DisasterGameTests.server;
import static com.terracore.gametest.DisasterGameTests.setUntilEnd;
import static com.terracore.gametest.EcologyGameTests.spawn;

import com.terracore.config.ServerConfig;
import com.terracore.livestock.HayTroughBlock;
import com.terracore.livestock.Livestock;
import com.terracore.livestock.LivestockContent;
import com.terracore.season.SeasonPhase;
import com.terracore.season.Seasons;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Cocho de feno e estresse do frio. Os que mudam a estação rodam em lotes próprios. */
@ForEachTest(idPrefix = "livestock_", groups = "livestock")
public final class LivestockGameTests {
    private static final String SIZE = "9x5x9";
    /** No meio do celeiro de {@link #buildBarn}. */
    private static final BlockPos TROUGH = new BlockPos(6, 1, 4);

    private LivestockGameTests() {
    }

    private static int hay(ExtendedGameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(HayTroughBlock.HAY);
    }

    private static void setHay(ExtendedGameTestHelper helper, BlockPos pos, int hay) {
        helper.setBlock(pos, LivestockContent.HAY_TROUGH.get().defaultBlockState().setValue(HayTroughBlock.HAY, hay));
    }

    /** Fechado por todos os lados, com 3 blocos de largura, 7 de comprimento e 3 de altura por dentro. */
    private static void buildBarn(ExtendedGameTestHelper helper) {
        BlockPos.betweenClosed(4, 1, 0, 8, 4, 8).forEach(pos -> {
            boolean inside = pos.getX() > 4 && pos.getX() < 8 && pos.getZ() > 0 && pos.getZ() < 8 && pos.getY() < 4;
            helper.setBlock(pos, inside ? Blocks.AIR : Blocks.OAK_PLANKS);
        });
    }

    private static void move(ExtendedGameTestHelper helper, Animal animal, BlockPos pos) {
        Vec3 feet = Vec3.atBottomCenterOf(helper.absolutePos(pos));
        animal.teleportTo(feet.x, feet.y, feet.z);
    }

    /** Usa o item no animal e devolve o que ficou na mão. */
    private static ItemStack useOn(GameTestPlayer player, Animal animal, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        player.interactOn(animal, InteractionHand.MAIN_HAND, Vec3.ZERO);
        return player.getMainHandItem();
    }

    private static void assertStressed(ExtendedGameTestHelper helper, Animal animal, boolean stressed) {
        helper.assertValueEqual(Livestock.isStressed(animal), stressed, "estresse de " + animal.getType());
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O cocho aceita trigo e fardos inteiros até encher, avisa o comparador e devolve o feno ao quebrar")
    static void trough(DynamicTest test) {
        test.onGameTest(helper -> {
            BlockPos pos = new BlockPos(4, 1, 4);
            helper.setBlock(pos, LivestockContent.HAY_TROUGH.get());
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(2, 1, 4));
            helper.assertValueEqual(comparator(helper, pos), 0, "comparador do cocho vazio");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 5));
            helper.useBlock(pos, player);
            helper.assertValueEqual(hay(helper, pos), 1, "porções com um trigo");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 4, "trigo que sobrou");
            helper.assertValueEqual(comparator(helper, pos), 1, "comparador com uma porção");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.HAY_BLOCK, 3));
            helper.useBlock(pos, player);
            helper.assertValueEqual(hay(helper, pos), 10, "porções com um fardo");
            helper.useBlock(pos, player);
            helper.assertValueEqual(hay(helper, pos), 10, "um fardo que não cabe inteiro fica de fora");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "fardos que sobraram");
            helper.assertTrue(helper.getBlockState(pos.above()).isAir() && helper.getBlockState(pos.west()).isAir(), "o fardo foi posto no chão");

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.useBlock(pos, player);
            helper.assertValueEqual(hay(helper, pos), 10, "porções depois de olhar o cocho");
            var drops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos), null, null, ItemStack.EMPTY);
            helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(LivestockContent.HAY_TROUGH_ITEM)), "o cocho não caiu: " + drops);
            helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(Items.WHEAT) && stack.getCount() == 10), "o feno não caiu: " + drops);

            setHay(helper, pos, HayTroughBlock.CAPACITY);
            helper.assertValueEqual(comparator(helper, pos), 15, "comparador do cocho cheio");
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 2400, batch = "livestock_winter")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "No inverno o animal ao relento para de produzir; no celeiro com feno ele se recupera, e o abrigado nunca para")
    static void barnAndTrough(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            setUntilEnd(helper, ServerConfig.INSTANCE.livestock.updateIntervalTicks, 20);
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            floor(helper, Blocks.STONE);
            buildBarn(helper);
            setHay(helper, TROUGH, 0);
            Seasons.setPhase(server(helper), SeasonPhase.MID_WINTER);
            GameTestPlayer farmer = TestPlayers.survivalAt(helper, new BlockPos(0, 1, 8));
            Cow housed = spawn(helper, EntityTypes.COW, new BlockPos(6, 1, 1), EntitySpawnReason.NATURAL);
            Cow cow = spawn(helper, EntityTypes.COW, new BlockPos(1, 1, 1), EntitySpawnReason.NATURAL);
            Sheep sheep = spawn(helper, EntityTypes.SHEEP, new BlockPos(1, 1, 4), EntitySpawnReason.NATURAL);
            Chicken chicken = spawn(helper, EntityTypes.CHICKEN, new BlockPos(1, 1, 6), EntitySpawnReason.NATURAL);
            sheep.setSheared(true);
            int[] eggTime = {0};
            helper.startSequence()
                    .thenWaitUntil(() -> List.of(cow, sheep, chicken).forEach(animal -> assertStressed(helper, animal, true)))
                    .thenExecute(() -> {
                        assertStressed(helper, housed, false);
                        helper.assertTrue(useOn(farmer, cow, Items.BUCKET).is(Items.BUCKET), "a vaca com frio deu leite");
                        helper.assertTrue(useOn(farmer, housed, Items.BUCKET).is(Items.MILK_BUCKET), "a vaca do celeiro não deu leite");
                        helper.assertTrue(useOn(farmer, cow, Items.WHEAT).is(Items.WHEAT), "a vaca com frio comeu o trigo");
                        helper.assertFalse(cow.isInLove(), "a vaca com frio quer procriar");
                        useOn(farmer, housed, Items.WHEAT);
                        helper.assertTrue(housed.isInLove(), "a vaca do celeiro não quer procriar");
                        sheep.ate();
                        helper.assertTrue(sheep.isSheared(), "a lã cresceu no frio");
                        eggTime[0] = chicken.eggTime;
                    })
                    .thenIdle(40)
                    .thenExecute(() -> {
                        helper.assertValueEqual(chicken.eggTime, eggTime[0], "espera pelo ovo no frio");
                        move(helper, cow, new BlockPos(6, 1, 2));
                        move(helper, sheep, new BlockPos(6, 1, 6));
                    })
                    .thenIdle(100)
                    .thenExecute(() -> {
                        assertStressed(helper, cow, true);
                        assertStressed(helper, sheep, true);
                        setHay(helper, TROUGH, HayTroughBlock.CAPACITY);
                    })
                    .thenWaitUntil(() -> {
                        assertStressed(helper, cow, false);
                        assertStressed(helper, sheep, false);
                        helper.assertFalse(sheep.isSheared(), "a lã não voltou no celeiro");
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(hay(helper, TROUGH) < HayTroughBlock.CAPACITY, "o feno não foi gasto");
                        helper.assertTrue(Livestock.isFed(cow), "a vaca não comeu");
                        helper.assertTrue(useOn(farmer, cow, Items.BUCKET).is(Items.MILK_BUCKET), "a vaca recuperada não deu leite");
                        assertStressed(helper, chicken, true);
                        ServerConfig.INSTANCE.livestock.coldStressEnabled.set(false);
                    })
                    .thenIdle(21)
                    .thenExecute(() -> {
                        ServerConfig.INSTANCE.livestock.coldStressEnabled.set(true);
                        assertStressed(helper, chicken, false);
                    })
                    .thenWaitUntil(() -> assertStressed(helper, chicken, true))
                    .thenExecute(() -> Seasons.setPhase(server(helper), SeasonPhase.MID_SUMMER))
                    .thenWaitUntil(() -> assertStressed(helper, chicken, false))
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 1200, batch = "livestock_goat")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A cabra, movida por outro tipo de cérebro, também anda até o cocho; comer ao relento não a livra do frio")
    static void goatFeeds(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            setUntilEnd(helper, ServerConfig.INSTANCE.livestock.updateIntervalTicks, 20);
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            floor(helper, Blocks.STONE);
            BlockPos trough = new BlockPos(7, 1, 4);
            setHay(helper, trough, 1);
            Seasons.setPhase(server(helper), SeasonPhase.MID_WINTER);
            Goat goat = spawn(helper, EntityTypes.GOAT, new BlockPos(1, 1, 4), EntitySpawnReason.NATURAL);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Livestock.isFed(goat), "a cabra não comeu"))
                    .thenExecute(() -> helper.assertValueEqual(hay(helper, trough), 0, "porções depois da refeição"))
                    .thenIdle(40)
                    .thenExecute(() -> assertStressed(helper, goat, true))
                    .thenSucceed();
        });
    }
}
