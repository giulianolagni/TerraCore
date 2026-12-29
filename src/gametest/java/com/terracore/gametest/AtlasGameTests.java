package com.terracore.gametest;

import com.terracore.atlas.AtlasModule;
import com.terracore.atlas.AtlasSyncPayload;
import com.terracore.atlas.MapTeleport;
import com.terracore.atlas.MapTeleportPayload;
import com.terracore.atlas.ShareWaypointPayload;
import com.terracore.atlas.WaypointIcon;
import com.terracore.atlas.WaypointShare;
import com.terracore.config.ServerConfig;
import com.terracore.core.Landmarks;
import com.terracore.core.Landmarks.Landmark;
import com.terracore.expedition.CargoSled;
import com.terracore.expedition.ExpeditionContent;
import com.terracore.shelter.ShelterContent;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** O que o servidor faz pelo atlas: lugares da tenda e do trenó, convites no chat e teleporte. */
@ForEachTest(idPrefix = "atlas_", groups = "atlas")
public final class AtlasGameTests {
    private static final String SIZE = "9x6x9";
    private static final BlockPos TENT_DOOR = new BlockPos(4, 1, 2);
    private static final BlockPos BESIDE = new BlockPos(1, 1, 1);

    private AtlasGameTests() {
    }

    private static List<Landmark> landmarks(ExtendedGameTestHelper helper, GameTestPlayer player) {
        return Landmarks.get(helper.getLevel().getServer()).of(player.getUUID());
    }

    private static GlobalPos global(ExtendedGameTestHelper helper, BlockPos pos) {
        return GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(pos));
    }

    private static void floor(ExtendedGameTestHelper helper) {
        BlockPos.betweenClosed(0, 0, 0, 8, 0, 8).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
    }

    private static void pitch(ExtendedGameTestHelper helper, GameTestPlayer player) {
        player.setYRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ShelterContent.PORTABLE_TENT_ITEM.get()));
        BlockPos floor = TENT_DOOR.below();
        BlockPos absolute = helper.absolutePos(floor);
        helper.useBlock(floor, player, new BlockHitResult(Vec3.atCenterOf(absolute).add(0, 0.5, 0), Direction.UP, absolute, false));
    }

    private static Stream<AtlasSyncPayload> syncs(GameTestPlayer player) {
        return player.getOutboundPackets(ClientboundCustomPayloadPacket.class).map(ClientboundCustomPayloadPacket::payload)
                .filter(AtlasSyncPayload.class::isInstance).map(AtlasSyncPayload.class::cast);
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Armar a tenda a marca no atlas do dono, que é avisado; desmontar ou quebrar a tira de lá")
    static void tentIsMarkedWhilePitched(DynamicTest test) {
        test.onGameTest(helper -> {
            floor(helper);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 0));
            pitch(helper, player);
            List<Landmark> marked = landmarks(helper, player);
            helper.assertValueEqual(marked.size(), 1, "lugares marcados");
            helper.assertValueEqual(marked.getFirst().kind(), Landmarks.Kind.TENT, "tipo");
            helper.assertValueEqual(marked.getFirst().pos(), global(helper, TENT_DOOR), "posição da porta");

            helper.runAfterDelay(2, () -> {
                helper.assertTrue(syncs(player).anyMatch(payload -> payload.landmarks().equals(marked)), "o dono não foi avisado");
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setShiftKeyDown(true);
                helper.useBlock(TENT_DOOR, player);
                player.setShiftKeyDown(false);
                helper.assertTrue(landmarks(helper, player).isEmpty(), "a tenda desmontada continua marcada");

                pitch(helper, player);
                helper.assertValueEqual(landmarks(helper, player), marked, "armada no mesmo lugar, é a mesma");
                player.gameMode.destroyBlock(helper.absolutePos(TENT_DOOR.above()));
                helper.assertTrue(landmarks(helper, player).isEmpty(), "a tenda quebrada continua marcada");
                helper.succeed();
            });
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O trenó fica marcado onde o condutor desceu, sai do mapa quando ele volta a subir e quando é destruído")
    static void sledIsMarkedWhereItWasLeft(DynamicTest test) {
        test.onGameTest(helper -> {
            floor(helper);
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            CargoSled sled = helper.spawn(ExpeditionContent.CARGO_SLED.get(), new BlockPos(4, 1, 4));
            helper.assertTrue(landmarks(helper, player).isEmpty(), "um trenó sem dono foi marcado");
            player.startRiding(sled);
            helper.assertTrue(landmarks(helper, player).isEmpty(), "marcado com o condutor em cima");
            player.stopRiding();
            helper.assertValueEqual(landmarks(helper, player), List.of(new Landmark(sled.getUUID(), player.getUUID(), Landmarks.Kind.SLED,
                    GlobalPos.of(helper.getLevel().dimension(), sled.blockPosition()))), "trenó estacionado");
            player.startRiding(sled);
            helper.assertTrue(landmarks(helper, player).isEmpty(), "continua marcado depois de subir");
            sled.discard();
            helper.assertTrue(landmarks(helper, player).isEmpty(), "um trenó destruído com o condutor em cima foi marcado");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O teleporte pelo mapa só vale no criativo ou para operadores, e o servidor pode desligá-lo")
    static void teleportNeedsPermission(DynamicTest test) {
        test.onGameTest(helper -> {
            floor(helper);
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            BlockPos target = new BlockPos(6, 1, 6);
            MapTeleportPayload request = new MapTeleportPayload(global(helper, target), true);
            helper.assertFalse(MapTeleport.isAllowed(player), "um jogador comum pode teleportar");
            helper.assertFalse(MapTeleport.teleport(player, request), "um jogador comum foi teleportado");
            helper.assertValueEqual(player.blockPosition(), helper.absolutePos(BESIDE), "posição do jogador comum");

            player.setGameMode(GameType.CREATIVE);
            ServerConfig.INSTANCE.atlas.teleportEnabled.set(false);
            boolean whileDisabled = MapTeleport.teleport(player, request);
            ServerConfig.INSTANCE.atlas.teleportEnabled.set(true);
            helper.assertFalse(whileDisabled, "teleportou com a opção desligada");

            player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(request));
            helper.assertValueEqual(player.blockPosition(), helper.absolutePos(target), "posição depois do pedido");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O teleporte não põe ninguém dentro da pedra nem da lava, e recusa um lugar fora do mundo")
    static void teleportFindsASafePlace(DynamicTest test) {
        test.onGameTest(helper -> {
            floor(helper);
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            player.setGameMode(GameType.CREATIVE);
            BlockPos buried = new BlockPos(6, 1, 6);
            helper.setBlock(buried, Blocks.STONE);
            helper.setBlock(buried.above(), Blocks.STONE);
            helper.assertTrue(MapTeleport.teleport(player, new MapTeleportPayload(global(helper, buried), true)), "não achou o alto da pedra");
            helper.assertValueEqual(player.blockPosition(), helper.absolutePos(buried.above(2)), "em cima da pedra");

            BlockPos lava = new BlockPos(2, 1, 6);
            helper.setBlock(lava, Blocks.LAVA);
            MapTeleport.teleport(player, new MapTeleportPayload(global(helper, lava), true));
            helper.assertFalse(player.isInLava() || helper.getLevel().getFluidState(player.blockPosition()).is(FluidTags.LAVA), "dentro da lava");

            BlockPos before = player.blockPosition();
            GlobalPos outside = GlobalPos.of(helper.getLevel().dimension(), new BlockPos(31_000_000, 64, 0));
            helper.assertFalse(MapTeleport.teleport(player, new MapTeleportPayload(outside, false)), "saiu do mundo");
            helper.assertValueEqual(player.blockPosition(), before, "posição depois do pedido recusado");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Um marcador compartilhado chega traduzível ao chat dos outros, e pedidos repetidos são ignorados")
    static void sharedWaypointReachesOthers(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer sender = TestPlayers.survivalAt(helper, BESIDE);
            GameTestPlayer friend = TestPlayers.survivalAt(helper, BESIDE.east());
            WaypointShare share = new WaypointShare("Mina " + helper.absolutePos(BESIDE).toShortString(), WaypointIcon.MINE, 0x9098A8, global(helper, BESIDE));
            sender.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(new ShareWaypointPayload(share)));
            sender.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(new ShareWaypointPayload(share)));
            helper.runAfterDelay(1, () -> {
                long received = friend.getOutboundPackets(ClientboundSystemChatPacket.class)
                        .filter(packet -> packet.content().getContents() instanceof TranslatableContents text
                                && text.getKey().equals("terracore.waypoint.share.message") && packet.content().toString().contains(share.token())).count();
                helper.assertValueEqual(received, 1L, "convites recebidos");
                helper.succeed();
            });
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "No modo imersivo só vê o mapa quem carrega a bússola")
    static void compassUnlocksTheMap(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            helper.assertTrue(AtlasModule.canUseMap(player, false), "sem o modo imersivo o mapa é livre");
            helper.assertFalse(AtlasModule.canUseMap(player, true), "viu o mapa sem a bússola");
            player.getInventory().add(new ItemStack(AtlasModule.CARTOGRAPHER_COMPASS.get()));
            helper.assertTrue(AtlasModule.canUseMap(player, true), "a bússola não liberou o mapa");
            helper.succeed();
        });
    }
}
