package com.terracore.season;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(EphemeralTestServerProvider.class)
class SeasonalMudTest {
    @Test
    void originalBlocksSurviveSaving(MinecraftServer server) {
        var mud = new SeasonalMud(Map.of(
                new BlockPos(1, 64, -3), Blocks.GRASS_BLOCK.defaultBlockState(),
                new BlockPos(2, -10, 5), Blocks.COARSE_DIRT.defaultBlockState()));
        var ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var tag = SeasonalMud.codec().codec().encodeStart(ops, mud).getOrThrow();
        assertEquals(mud, SeasonalMud.codec().codec().parse(ops, tag).getOrThrow());
    }
}
