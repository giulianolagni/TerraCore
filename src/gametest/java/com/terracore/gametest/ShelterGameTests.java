package com.terracore.gametest;

import com.terracore.climate.Climate;
import com.terracore.config.ServerConfig;
import com.terracore.core.ModEffects;
import com.terracore.health.VitalsPayload;
import com.terracore.shelter.ShelterContent;
import com.terracore.shelter.ShelterState;
import com.terracore.shelter.Shelters;
import com.terracore.shelter.SmokeHazard;
import com.terracore.shelter.SoundMuffling;
import com.terracore.thermal.BodyMath;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Cômodos, calor e fumaça com blocos de verdade. Cada varredura é feita na hora, sem depender do cache. */
@ForEachTest(idPrefix = "shelter_", groups = "shelter")
public final class ShelterGameTests {
    private static final String SIZE = "9x6x9";
    static final BlockPos INSIDE = new BlockPos(4, 1, 4);
    private static final BlockPos FIRE = new BlockPos(3, 1, 3);
    private static final BlockPos ROOF_OVER_FIRE = new BlockPos(3, 3, 3);
    private static final BlockPos DOOR = new BlockPos(4, 1, 2);

    private ShelterGameTests() {
    }

    /** Cabana com interior de 3x2x3. */
    static void buildCabin(ExtendedGameTestHelper helper, Block walls) {
        BlockPos.betweenClosed(2, 0, 2, 6, 3, 6).forEach(pos -> helper.setBlock(pos, walls));
        BlockPos.betweenClosed(3, 1, 3, 5, 2, 5).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
    }

    private static ShelterState scan(ExtendedGameTestHelper helper) {
        return Shelters.scan(helper.getLevel(), helper.absolutePos(INSIDE.above()));
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Uma cabana fechada é abrigo e o campo aberto não; madeira isola mais que cobre")
    static void closedCabin(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.assertFalse(scan(helper).enclosed(), "campo aberto contou como abrigo");
            buildCabin(helper, Blocks.OAK_PLANKS);
            ShelterState wooden = scan(helper);
            helper.assertTrue(wooden.enclosed(), "a cabana não contou como abrigo");
            helper.assertFalse(wooden.ventilated(), "a cabana não tem aberturas");
            helper.assertValueEqual(wooden.volume(), 18, "volume");
            buildCabin(helper, Blocks.COPPER_BLOCK.weathering().unaffected());
            helper.assertTrue(scan(helper).insulation() < wooden.insulation(), "cobre isolou mais que madeira");
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Um poço a céu aberto não é abrigo; com uma tampa, passa a ser")
    static void openPit(DynamicTest test) {
        test.onGameTest(helper -> {
            BlockPos.betweenClosed(2, 0, 2, 6, 3, 6).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
            BlockPos.betweenClosed(4, 1, 4, 4, 3, 4).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
            helper.assertFalse(scan(helper).enclosed(), "o poço aberto contou como abrigo");
            helper.setBlock(INSIDE.above(2), Blocks.DIRT);
            helper.assertTrue(scan(helper).enclosed(), "o poço tampado não contou como abrigo");
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A fogueira aquece a cabana; sem chaminé a fumaça fica presa, com um furo no teto ela sai")
    static void chimneyReleasesSmoke(DynamicTest test) {
        test.onGameTest(helper -> {
            buildCabin(helper, Blocks.OAK_PLANKS);
            helper.setBlock(FIRE, Blocks.CAMPFIRE);
            ShelterState sealed = scan(helper);
            helper.assertTrue(sealed.heat() > 5, "calor: " + sealed.heat());
            helper.assertTrue(sealed.smoke() >= 1, "fumaça: " + sealed.smoke());

            helper.setBlock(ROOF_OVER_FIRE, Blocks.AIR);
            ShelterState chimney = scan(helper);
            helper.assertTrue(chimney.enclosed(), "a chaminé desfez o abrigo");
            helper.assertTrue(chimney.ventilated(), "a chaminé não contou como abertura");
            helper.assertTrue(chimney.smoke() == 0, "fumaça com chaminé: " + chimney.smoke());
            helper.assertTrue(chimney.heat() > 5, "calor com chaminé: " + chimney.heat());

            helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
            helper.assertTrue(scan(helper).heat() == 0, "fogueira apagada aqueceu");
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Portas fechadas e vidraças vedam o ar; a porta aberta ventila")
    static void doorsAndPanes(DynamicTest test) {
        test.onGameTest(helper -> {
            buildCabin(helper, Blocks.OAK_PLANKS);
            helper.setBlock(new BlockPos(2, 2, 4), Blocks.GLASS_PANE);
            var door = Blocks.OAK_DOOR.defaultBlockState();
            helper.setBlock(DOOR, door);
            helper.setBlock(DOOR.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            ShelterState closed = scan(helper);
            helper.assertTrue(closed.enclosed() && !closed.ventilated(), "porta fechada ou vidraça vazou: " + closed);

            helper.setBlock(DOOR, door.setValue(DoorBlock.OPEN, true));
            helper.setBlock(DOOR.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.OPEN, true));
            ShelterState open = scan(helper);
            helper.assertTrue(open.enclosed() && open.ventilated(), "porta aberta não ventilou: " + open);
            helper.assertTrue(open.insulation() < closed.insulation(), "a porta aberta não reduziu o isolamento");
            helper.succeed();
        });
    }

    /** Fração do som de fora que o cliente toca com o último estado recebido. */
    private static double audible(GameTestPlayer player) {
        return player.getOutboundPayloads(VitalsPayload.class).reduce((first, last) -> last)
                .map(vitals -> SoundMuffling.audible(vitals.enclosed(), vitals.ventilated(), 15, 0, 1)).orElse(-1.0);
    }

    @GameTest(skyAccess = true, timeoutTicks = 800)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O som de fora chega inteiro ao ar livre, abafado na cabana fechada e um pouco mais alto com a porta aberta")
    static void shelterMufflesOutdoorSounds(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, INSIDE);
            double[] sealed = new double[1];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertValueEqual(audible(player), 1.0, "som ao ar livre"))
                    .thenExecute(() -> buildCabin(helper, Blocks.OAK_PLANKS))
                    .thenWaitUntil(() -> helper.assertTrue(audible(player) > 0 && audible(player) < 0.25, "a cabana não abafou o som: " + audible(player)))
                    .thenExecute(() -> {
                        sealed[0] = audible(player);
                        helper.setBlock(DOOR, Blocks.AIR);
                        helper.setBlock(DOOR.above(), Blocks.AIR);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(audible(player) > sealed[0] && audible(player) < 1, "a porta aberta não mudou o som: " + audible(player)))
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, batch = "shelter_smoke")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A fumaça primeiro faz tossir, só depois fere, e ar limpo resolve; com o multiplicador em zero nada acontece")
    static void smokeIsGradual(DynamicTest test) {
        test.onGameTest(helper -> {
            buildCabin(helper, Blocks.OAK_PLANKS);
            helper.setBlock(FIRE, Blocks.CAMPFIRE);
            GameTestPlayer player = TestPlayers.survivalAt(helper, INSIDE);
            ShelterState room = scan(helper);
            var multiplier = ServerConfig.INSTANCE.shelter.smokeMultiplier;
            multiplier.set(0.0);
            try {
                helper.assertTrue(SmokeHazard.update(player, room, 600) == 0, "o multiplicador zero não desligou a fumaça");
            } finally {
                multiplier.set(1.0);
            }
            float health = player.getHealth();
            while (SmokeHazard.update(player, room, 1) < 0.5) {
                helper.assertValueEqual(player.getHealth(), health, "vida antes da tosse");
            }
            helper.assertTrue(player.hasEffect(ModEffects.SMOKE_INHALATION), "sem aviso de fumaça");
            helper.assertValueEqual(player.getHealth(), health, "vida durante a tosse");
            for (int second = 0; second < 60; second++) {
                SmokeHazard.update(player, room, 1);
            }
            helper.assertTrue(player.getHealth() < health, "a fumaça no máximo não feriu");
            SmokeHazard.update(player, ShelterState.NONE, 30);
            helper.assertFalse(player.hasEffect(ModEffects.SMOKE_INHALATION), "o ar limpo não resolveu");
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true, batch = "shelter_toggle")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Com o módulo desligado não há abrigo, calor nem fumaça")
    static void disabledModule(DynamicTest test) {
        test.onGameTest(helper -> {
            buildCabin(helper, Blocks.OAK_PLANKS);
            helper.setBlock(FIRE, Blocks.CAMPFIRE);
            var toggle = ServerConfig.INSTANCE.shelter.enabled;
            toggle.set(false);
            try {
                helper.assertValueEqual(scan(helper), ShelterState.NONE, "abrigo com o módulo desligado");
            } finally {
                toggle.set(true);
            }
            helper.succeed();
        });
    }

    private static final BlockPos TENT_DOOR = new BlockPos(4, 1, 2);
    private static final BlockPos TENT_INSIDE = new BlockPos(4, 1, 3);

    /** Usa a tenda no chão, olhando para o sul: a porta fica virada para o norte. */
    private static void pitch(ExtendedGameTestHelper helper, GameTestPlayer player, ItemStack tent) {
        BlockPos floor = TENT_DOOR.below();
        player.setYRot(0);
        player.setXRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, tent);
        BlockPos absolute = helper.absolutePos(floor);
        helper.useBlock(floor, player, new BlockHitResult(Vec3.atCenterOf(absolute).add(0, 0.5, 0), Direction.UP, absolute, false));
    }

    private static long tentBlocks(ExtendedGameTestHelper helper) {
        return BlockPos.betweenClosedStream(0, 0, 0, 8, 5, 8).filter(pos -> helper.getBlockState(pos).is(ShelterContent.PORTABLE_TENT.get())).count();
    }

    private static List<ItemStack> droppedTents(ExtendedGameTestHelper helper) {
        return helper.getEntities(EntityTypes.ITEM, TENT_INSIDE, 6).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(ShelterContent.PORTABLE_TENT_ITEM)).toList();
    }

    @GameTest(skyAccess = true, timeoutTicks = 200)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A tenda armada é abrigo de verdade contra frio e chuva, a porta ventila, e desmontá-la devolve um único item com o nome")
    static void tentRoundTrip(DynamicTest test) {
        test.onGameTest(helper -> {
            var level = helper.getLevel();
            BlockPos inside = helper.absolutePos(TENT_INSIDE);
            DisasterGameTests.floor(helper, Blocks.STONE);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 0));
            ItemStack tent = new ItemStack(ShelterContent.PORTABLE_TENT_ITEM.get());
            tent.set(DataComponents.CUSTOM_NAME, Component.literal("Acampamento"));
            helper.assertFalse(Shelters.scan(level, inside).enclosed(), "campo aberto contou como abrigo");
            helper.assertTrue(Climate.isUnderOpenSky(level, inside), "o cenário não está a céu aberto");

            pitch(helper, player, tent);
            helper.assertTrue(player.getMainHandItem().isEmpty(), "armar não gastou o item");
            helper.assertValueEqual(tentBlocks(helper), 17L, "blocos da tenda");
            helper.assertTrue(helper.getBlockState(TENT_INSIDE).isAir(), "o interior não está livre");
            ShelterState closed = Shelters.scan(level, inside);
            helper.assertTrue(closed.enclosed() && !closed.ventilated(), "a tenda fechada não vedou: " + closed);
            helper.assertTrue(BodyMath.surroundings(-20, closed) > -5, "dentro da tenda a -20 °C faz " + BodyMath.surroundings(-20, closed));
            helper.assertFalse(Climate.isUnderOpenSky(level, inside), "a chuva entra na tenda");

            player.setShiftKeyDown(false);
            helper.useBlock(TENT_DOOR, player);
            ShelterState open = Shelters.scan(level, inside);
            helper.assertTrue(open.enclosed() && open.ventilated(), "a porta aberta não ventilou: " + open);
            helper.useBlock(TENT_DOOR.above(), player);
            helper.assertFalse(Shelters.scan(level, inside).ventilated(), "a porta não fechou");

            player.setShiftKeyDown(true);
            helper.useBlock(TENT_INSIDE.above().south(), player);
            player.setShiftKeyDown(false);
            helper.assertValueEqual(tentBlocks(helper), 0L, "blocos depois de desmontar");
            helper.assertValueEqual(player.getInventory().countItem(ShelterContent.PORTABLE_TENT_ITEM.get()), 1, "tendas no inventário");
            helper.assertTrue(droppedTents(helper).isEmpty(), "a tenda também caiu no chão");
            ItemStack packed = player.getMainHandItem();
            helper.assertTrue(packed.is(ShelterContent.PORTABLE_TENT_ITEM) && packed.getHoverName().getString().equals("Acampamento"), "voltou como " + packed);

            pitch(helper, player, packed);
            helper.assertValueEqual(tentBlocks(helper), 17L, "blocos ao armar de novo");
            player.gameMode.destroyBlock(helper.absolutePos(TENT_INSIDE.above()));
            helper.assertValueEqual(tentBlocks(helper), 0L, "blocos depois de quebrar o teto");
            helper.assertValueEqual(droppedTents(helper).stream().mapToInt(ItemStack::getCount).sum(), 1, "tendas no chão");
            helper.assertValueEqual(player.getInventory().countItem(ShelterContent.PORTABLE_TENT_ITEM.get()), 0, "tendas no inventário depois de quebrar");
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A tenda não arma sem espaço ou sem chão, nem apaga blocos, e não gasta o item; destruir a porta a derruba inteira")
    static void tentNeedsRoom(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.floor(helper, Blocks.STONE);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 0));
            ItemStack tent = new ItemStack(ShelterContent.PORTABLE_TENT_ITEM.get());
            for (BlockPos obstacle : List.of(TENT_INSIDE, new BlockPos(3, 2, 4))) {
                helper.setBlock(obstacle, Blocks.OAK_PLANKS);
                pitch(helper, player, tent);
                helper.assertValueEqual(tentBlocks(helper), 0L, "armou por cima de " + obstacle);
                helper.assertBlockPresent(Blocks.OAK_PLANKS, obstacle);
                helper.setBlock(obstacle, Blocks.AIR);
            }
            BlockPos hole = new BlockPos(5, 0, 4);
            helper.setBlock(hole, Blocks.AIR);
            pitch(helper, player, tent);
            helper.assertValueEqual(tentBlocks(helper), 0L, "armou sobre um buraco");
            helper.setBlock(hole, Blocks.STONE);
            helper.assertValueEqual(tent.getCount(), 1, "gastou o item sem armar");

            pitch(helper, player, tent);
            helper.assertValueEqual(tentBlocks(helper), 17L, "blocos da tenda");
            helper.getLevel().destroyBlock(helper.absolutePos(TENT_DOOR), true);
            helper.assertValueEqual(tentBlocks(helper), 0L, "blocos depois de destruir a porta");
            helper.assertValueEqual(droppedTents(helper).stream().mapToInt(ItemStack::getCount).sum(), 1, "tendas no chão");
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A tenda arma no chão coberto de neve alta, e desmontá-la derruba a neve que ficou no teto")
    static void tentInSnow(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.floor(helper, Blocks.STONE);
            var deepSnow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3);
            BlockPos.betweenClosed(0, 1, 0, 8, 1, 8).forEach(pos -> helper.setBlock(pos, deepSnow));
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 2, 0));
            player.setYRot(0);
            player.setXRot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ShelterContent.PORTABLE_TENT_ITEM.get()));
            BlockPos clicked = helper.absolutePos(TENT_DOOR);
            helper.useBlock(TENT_DOOR, player, new BlockHitResult(Vec3.atCenterOf(clicked).add(0, -0.1, 0), Direction.UP, clicked, false));
            helper.assertValueEqual(tentBlocks(helper), 17L, "blocos da tenda armada na neve");
            helper.assertBlockPresent(ShelterContent.PORTABLE_TENT.get(), TENT_DOOR);
            helper.assertTrue(helper.getBlockState(TENT_INSIDE).isAir(), "a neve ficou dentro da tenda");
            helper.assertTrue(Shelters.scan(helper.getLevel(), helper.absolutePos(TENT_INSIDE)).enclosed(), "a tenda na neve não abrigou");

            List<BlockPos> roof = List.of(TENT_INSIDE.above(2), new BlockPos(3, 3, 2), new BlockPos(5, 3, 4));
            roof.forEach(pos -> helper.setBlock(pos, deepSnow));
            player.setShiftKeyDown(true);
            helper.useBlock(TENT_INSIDE.above(), player);
            helper.assertValueEqual(tentBlocks(helper), 0L, "blocos depois de desmontar");
            roof.forEach(pos -> helper.assertTrue(helper.getBlockState(pos).isAir(), "neve flutuando em " + pos));
            helper.assertValueEqual(player.getInventory().countItem(ShelterContent.PORTABLE_TENT_ITEM.get()), 1, "tendas no inventário");
            helper.succeed();
        });
    }
}
