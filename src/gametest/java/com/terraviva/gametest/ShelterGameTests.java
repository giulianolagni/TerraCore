package com.terraviva.gametest;

import com.terraviva.config.ServerConfig;
import com.terraviva.core.ModEffects;
import com.terraviva.shelter.ShelterState;
import com.terraviva.shelter.Shelters;
import com.terraviva.shelter.SmokeHazard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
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
}
