package com.terracore.gametest;

import com.terracore.config.ServerConfig;
import com.terracore.expedition.CargoSled;
import com.terracore.expedition.ExpeditionContent;
import com.terracore.season.SeasonDate;
import com.terracore.season.Seasons;
import com.terracore.shelter.ShelterContent;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Saco de dormir e trenó de carga. */
@ForEachTest(idPrefix = "expedition_", groups = "expedition")
public final class ExpeditionGameTests {
    private static final String SIZE = "9x5x9";
    private static final String TRACK = "15x5x9";
    private static final BlockPos INSIDE = new BlockPos(4, 1, 3);
    private static final long NOON = 6000;
    private static final long NIGHT = 18000;
    /** Virado para o leste, ao longo da pista. */
    private static final float EAST = -90;

    private ExpeditionGameTests() {
    }

    /** Usa o item no chão, olhando para o sul. */
    private static void placeOnFloor(ExtendedGameTestHelper helper, GameTestPlayer player, BlockPos pos, ItemStack stack) {
        player.setYRot(0);
        player.setXRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos floor = helper.absolutePos(pos.below());
        helper.useBlock(pos.below(), player, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
    }

    private static boolean isBag(ExtendedGameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).is(ExpeditionContent.SLEEPING_BAG.get());
    }

    @GameTest(timeoutTicks = 600, batch = "expedition_night")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Dentro da tenda, o saco de dormir recusa o dia, pula a noite e mantém o renascimento na cama de casa")
    static void sleepingBagKeepsTheRespawnPoint(DynamicTest test) {
        test.onGameTest(helper -> {
            MinecraftServer server = DisasterGameTests.server(helper);
            SeasonDate date = Seasons.date(server);
            long clock = helper.getLevel().getOverworldClockTime();
            helper.addEndListener(success -> {
                DisasterGameTests.setClock(server, clock);
                Seasons.setDayOfYear(server, date.dayOfYear());
            });
            DisasterGameTests.floor(helper, Blocks.STONE);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 0));
            var home = new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(0, 1, 8)), 0, 0), false);
            player.setRespawnPosition(home, false);

            placeOnFloor(helper, player, new BlockPos(4, 1, 2), new ItemStack(ShelterContent.PORTABLE_TENT_ITEM.get()));
            helper.assertTrue(helper.getBlockState(INSIDE.above()).is(ShelterContent.PORTABLE_TENT.get()), "a tenda não armou");
            Vec3 door = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 1, 1)));
            player.setPos(door.x, door.y, door.z);
            placeOnFloor(helper, player, INSIDE, new ItemStack(ExpeditionContent.SLEEPING_BAG_ITEM.get()));
            helper.assertTrue(isBag(helper, INSIDE), "o saco não coube na tenda");
            helper.assertTrue(player.getMainHandItem().isEmpty(), "abrir o saco não gastou o item");

            DisasterGameTests.setClock(server, NOON);
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        helper.useBlock(INSIDE, player);
                        helper.assertFalse(player.isSleeping(), "dormiu de dia");
                        DisasterGameTests.setClock(server, NIGHT);
                    })
                    .thenIdle(5)
                    .thenExecute(() -> {
                        helper.assertTrue(helper.getLevel().isDarkOutside(), "não anoiteceu");
                        helper.useBlock(INSIDE, player);
                        helper.assertTrue(player.isSleeping(), "não dormiu");
                    })
                    .thenWaitUntil(() -> helper.assertFalse(player.isSleeping(), "ainda dorme"))
                    .thenIdle(5)
                    .thenExecute(() -> {
                        helper.assertFalse(helper.getLevel().isDarkOutside(), "a noite não passou");
                        helper.assertTrue(home.equals(player.getRespawnConfig()), "o renascimento mudou para " + player.getRespawnConfig());
                        helper.assertTrue(isBag(helper, INSIDE), "o saco sumiu ao acordar");
                    })
                    .thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Agachar e usar enrola o saco de volta, ele cai sem chão, e com o módulo desligado ninguém dorme nele")
    static void sleepingBagIsPortable(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.floor(helper, Blocks.STONE);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 1));
            placeOnFloor(helper, player, INSIDE, new ItemStack(ExpeditionContent.SLEEPING_BAG_ITEM.get()));
            helper.assertTrue(isBag(helper, INSIDE), "não abriu o saco");
            helper.assertValueEqual(helper.getBlockState(INSIDE).getValue(HorizontalDirectionalBlock.FACING), Direction.SOUTH, "lado da cabeça");
            var enabled = ServerConfig.INSTANCE.expedition.enabled;
            try {
                enabled.set(false);
                helper.useBlock(INSIDE, player);
                helper.assertFalse(player.isSleeping(), "dormiu com o módulo desligado");
            } finally {
                enabled.set(true);
            }
            player.setShiftKeyDown(true);
            helper.useBlock(INSIDE, player);
            helper.assertFalse(isBag(helper, INSIDE), "não enrolou");
            helper.assertValueEqual(player.getInventory().countItem(ExpeditionContent.SLEEPING_BAG_ITEM.get()), 1, "sacos no inventário");

            helper.setBlock(INSIDE, ExpeditionContent.SLEEPING_BAG.get());
            helper.setBlock(INSIDE.below(), Blocks.AIR);
            helper.assertFalse(isBag(helper, INSIDE), "ficou no ar");
            helper.succeed();
        });
    }

    private static CargoSled sled(ExtendedGameTestHelper helper, BlockPos pos) {
        CargoSled sled = helper.spawn(ExpeditionContent.CARGO_SLED.get(), pos);
        sled.setYRot(EAST);
        return sled;
    }

    private static void lane(ExtendedGameTestHelper helper, int z, Block floor, Block cover) {
        for (int x = 0; x < 15; x++) {
            for (int side = -1; side <= 1; side++) {
                helper.setBlock(new BlockPos(x, 0, z + side), floor);
                helper.setBlock(new BlockPos(x, 1, z + side), cover);
            }
        }
    }

    @GameTest(timeoutTicks = 400)
    @EmptyTemplate(TRACK)
    @TestHolder(description = "Com o mesmo empurrão, o trenó desliza muito mais no gelo que na neve, e mais nela que na terra")
    static void sledGlidesOnIceAndSnow(DynamicTest test) {
        test.onGameTest(helper -> {
            lane(helper, 1, Blocks.PACKED_ICE, Blocks.AIR);
            // Uma camada fina de neve já basta.
            lane(helper, 4, Blocks.DIRT, Blocks.SNOW);
            lane(helper, 7, Blocks.DIRT, Blocks.AIR);
            List<CargoSled> sleds = List.of(sled(helper, new BlockPos(1, 1, 1)), sled(helper, new BlockPos(1, 1, 4)), sled(helper, new BlockPos(1, 1, 7)));
            double[] start = new double[3];
            helper.startSequence()
                    .thenIdle(10)
                    .thenExecute(() -> {
                        for (int i = 0; i < 3; i++) {
                            start[i] = sleds.get(i).getX();
                            sleds.get(i).setDeltaMovement(0.25, 0, 0);
                        }
                    })
                    .thenIdle(150)
                    .thenExecute(() -> {
                        double ice = sleds.get(0).getX() - start[0];
                        double snow = sleds.get(1).getX() - start[1];
                        double dirt = sleds.get(2).getX() - start[2];
                        helper.assertTrue(ice > 1.8 * snow && snow > 3 * dirt && dirt > 0, "gelo " + ice + ", neve " + snow + ", terra " + dirt);
                    })
                    .thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O jogador sobe no trenó, abre o baú agachado, e o trenó destruído solta a si mesmo e a carga")
    static void sledCarriesPlayerAndCargo(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.floor(helper, Blocks.SNOW_BLOCK);
            CargoSled sled = sled(helper, new BlockPos(4, 1, 4));
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 2));
            helper.assertValueEqual(sled.getContainerSize(), 27, "espaços do baú");
            sled.setItem(26, new ItemStack(Items.IRON_INGOT, 40));

            player.setShiftKeyDown(true);
            sled.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(player.containerMenu != player.inventoryMenu, "não abriu o baú");
            helper.assertTrue(player.containerMenu.getSlot(26).getItem().is(Items.IRON_INGOT), "o menu não é o do baú");
            player.closeContainer();
            player.setShiftKeyDown(false);
            sled.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(player.getVehicle() == sled && sled.getControllingPassenger() == player, "não subiu no trenó");
            player.stopRiding();

            sled.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 100);
            helper.assertTrue(sled.isRemoved(), "o trenó resistiu");
            List<ItemStack> dropped = helper.getEntities(EntityTypes.ITEM, new BlockPos(4, 1, 4), 4).stream().map(item -> item.getItem()).toList();
            helper.assertValueEqual(dropped.stream().filter(stack -> stack.is(ExpeditionContent.CARGO_SLED_ITEM)).count(), 1L, "trenós no chão");
            helper.assertValueEqual(dropped.stream().filter(stack -> stack.is(Items.IRON_INGOT)).mapToInt(ItemStack::getCount).sum(), 40, "ferro no chão");
            helper.succeed();
        });
    }

    private static Wolf wolf(ExtendedGameTestHelper helper, BlockPos pos, GameTestPlayer owner, boolean tame) {
        Wolf wolf = helper.spawn(EntityTypes.WOLF, pos);
        if (tame) {
            wolf.tame(owner);
            wolf.setOrderedToSit(false);
        }
        return wolf;
    }

    @GameTest(timeoutTicks = 400)
    @EmptyTemplate(TRACK)
    @TestHolder(description = "Lobos domados na guia são atrelados com um clique e arrastam o trenó na neve; um lobo selvagem não")
    static void tamedWolvesPullTheSled(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.floor(helper, Blocks.SNOW_BLOCK);
            lane(helper, 2, Blocks.SNOW_BLOCK, Blocks.AIR);
            lane(helper, 6, Blocks.SNOW_BLOCK, Blocks.AIR);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(1, 1, 4));
            CargoSled pulled = sled(helper, new BlockPos(2, 1, 2));
            CargoSled still = sled(helper, new BlockPos(2, 1, 6));
            Wolf tame = wolf(helper, new BlockPos(3, 1, 2), player, true);
            Wolf wild = wolf(helper, new BlockPos(3, 1, 6), player, false);
            tame.setLeashedTo(player, true);
            player.setShiftKeyDown(true);
            pulled.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(tame.getLeashHolder() == pulled, "o clique não atrelou o lobo");
            wild.setLeashedTo(still, true);
            helper.assertTrue(CargoSled.canPull(tame) && !CargoSled.canPull(wild), "quem pode puxar");

            // Parados à frente, com a corda esticada.
            for (Wolf wolf : List.of(tame, wild)) {
                wolf.setNoAi(true);
                wolf.setPos(wolf.getX() + 4.5, wolf.getY(), wolf.getZ());
            }
            double start = pulled.getX();
            double stillStart = still.getX();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(pulled.getX() - start > 1, "o lobo não puxou: " + (pulled.getX() - start)))
                    .thenExecute(() -> {
                        helper.assertValueEqual(pulled.team(), List.of(tame), "animais atrelados");
                        helper.assertTrue(still.team().isEmpty() && Math.abs(still.getX() - stillStart) < 0.2, "o lobo selvagem puxou");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 400)
    @EmptyTemplate(TRACK)
    @TestHolder(description = "Com um condutor, o lobo atrelado corre para a frente do trenó")
    static void hitchedWolfRunsAhead(DynamicTest test) {
        test.onGameTest(helper -> {
            for (int z = 1; z <= 7; z += 3) {
                lane(helper, z, Blocks.SNOW_BLOCK, Blocks.AIR);
            }
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 2));
            CargoSled sled = sled(helper, new BlockPos(4, 1, 4));
            Wolf wolf = wolf(helper, new BlockPos(2, 1, 4), player, true);
            wolf.setLeashedTo(sled, true);
            helper.assertTrue(player.startRiding(sled), "não subiu no trenó");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(wolf.getX() - sled.getX() > 2.5, "o lobo está a " + (wolf.getX() - sled.getX()) + " blocos à frente"))
                    .thenExecute(() -> helper.assertTrue(sled.team().equals(List.of(wolf)), "o lobo não está na equipe"))
                    .thenSucceed();
        });
    }

    @GameTest(batch = "expedition_disabled")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Com o módulo desligado o trenó não desliza na neve, mas guarda a carga")
    static void disabledModuleKeepsTheCargo(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.setUntilEnd(helper, ServerConfig.INSTANCE.expedition.enabled, false);
            DisasterGameTests.floor(helper, Blocks.SNOW_BLOCK);
            CargoSled sled = sled(helper, new BlockPos(2, 1, 4));
            sled.setItem(0, new ItemStack(Items.COAL, 7));
            helper.startSequence()
                    .thenIdle(10)
                    .thenExecute(() -> sled.setDeltaMovement(0.25, 0, 0))
                    .thenIdle(60)
                    .thenExecute(() -> {
                        double distance = sled.position().x - helper.absoluteVec(new Vec3(2.5, 1, 4.5)).x;
                        helper.assertTrue(distance < 1, "deslizou " + distance);
                        helper.assertValueEqual(sled.getItem(0).getCount(), 7, "carga");
                    })
                    .thenSucceed();
        });
    }
}
