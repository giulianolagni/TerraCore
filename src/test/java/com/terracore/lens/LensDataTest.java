package com.terracore.lens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.climate.Wind;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Os dados do inspetor. O servidor carrega as tags que dizem que ferramenta serve para cada bloco. */
@ExtendWith(EphemeralTestServerProvider.class)
class LensDataTest {
    @Test
    void answerSurvivesTheNetwork(MinecraftServer server) {
        LensDataPayload sent = new LensDataPayload(LensTarget.of(new BlockPos(-30_000_000, -64, 29_999_999)),
                List.of(LensLine.text(Component.translatable("terracore.lens.no_ice")), LensLine.bar(Component.translatable("terracore.lens.growth", 40), 0.4)));
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess(), ConnectionType.NEOFORGE);
        LensDataPayload.STREAM_CODEC.encode(buffer, sent);
        LensDataPayload received = LensDataPayload.STREAM_CODEC.decode(buffer);
        assertEquals(sent, received);
        assertEquals(new BlockPos(-30_000_000, -64, 29_999_999), received.target().pos());
        assertFalse(received.lines().get(0).hasBar());
        assertEquals(0.4, received.lines().get(1).fraction(), 1e-9);
    }

    @Test
    void barsStayInsideThePanel() {
        assertEquals(1, LensLine.bar(Component.empty(), 7).fraction());
        assertEquals(0, LensLine.bar(Component.empty(), -1).fraction());
        assertTrue(LensLine.bar(Component.empty(), 0).hasBar(), "uma barra vazia ainda é uma barra");
    }

    @Test
    void recommendedToolFollowsTheTags(MinecraftServer server) {
        assertEquals(Items.WOODEN_PICKAXE, HarvestTool.recommended(Blocks.STONE.defaultBlockState()));
        assertEquals(Items.STONE_PICKAXE, HarvestTool.recommended(Blocks.IRON_ORE.defaultBlockState()));
        assertEquals(Items.IRON_PICKAXE, HarvestTool.recommended(Blocks.DIAMOND_ORE.defaultBlockState()));
        assertEquals(Items.DIAMOND_PICKAXE, HarvestTool.recommended(Blocks.OBSIDIAN.defaultBlockState()));
        assertEquals(Items.WOODEN_AXE, HarvestTool.recommended(Blocks.OAK_LOG.defaultBlockState()));
        assertEquals(Items.WOODEN_SHOVEL, HarvestTool.recommended(Blocks.DIRT.defaultBlockState()));
        assertEquals(Items.WOODEN_HOE, HarvestTool.recommended(Blocks.HAY_BLOCK.defaultBlockState()));
        assertNull(HarvestTool.recommended(Blocks.GLASS.defaultBlockState()));
    }

    @Test
    void compassTurnsFromEastToSouth() {
        assertEquals(Compass.EAST, Compass.of(0));
        assertEquals(Compass.SOUTH, Compass.of(Math.PI / 2));
        assertEquals(Compass.NORTH, Compass.of(-Math.PI / 2));
        assertEquals(Compass.EAST, Compass.of(2 * Math.PI - 0.1));
        assertEquals(Compass.NORTHWEST, Compass.of(-3 * Math.PI / 4));
        assertEquals(Compass.WEST, Compass.opposite(0));
    }

    private static TranslatableContents wind(double speed, boolean openSky) {
        return (TranslatableContents) BlockInspector.wind(new Wind(0, speed), openSky).getContents();
    }

    /** O vento sopra para o leste, então vem do oeste. */
    @Test
    void windIsNamedAfterWhereItComesFrom() {
        TranslatableContents blowing = wind(1, true);
        assertEquals("terracore.lens.wind", blowing.getKey());
        assertEquals(Component.translatable("terracore.compass.west"), blowing.getArgs()[0]);
        assertEquals("terracore.lens.wind_calm", wind(0, true).getKey());
        assertEquals("terracore.lens.wind_sheltered", wind(1, false).getKey());
    }
}
