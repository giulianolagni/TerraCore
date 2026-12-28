package com.terracore.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;

/** Troca o bioma da área de um teste. O mundo dos GameTests é um deserto, onde nada congela nem chove. */
final class TestBiomes {
    /** Os biomas são guardados em células de 4 blocos; a margem cobre as que cruzam a borda do teste. */
    private static final int MARGIN = 4;
    private static final int MAX_SIZE = 11;

    private TestBiomes() {
    }

    static void set(ExtendedGameTestHelper helper, ResourceKey<Biome> biome) {
        ServerLevel level = helper.getLevel();
        FillBiomeCommand.fill(level,
                helper.absolutePos(BlockPos.ZERO).offset(-MARGIN, -MARGIN, -MARGIN),
                helper.absolutePos(BlockPos.ZERO).offset(MAX_SIZE + MARGIN, MAX_SIZE + MARGIN, MAX_SIZE + MARGIN),
                level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome));
        helper.assertTrue(level.getBiome(helper.absolutePos(new BlockPos(4, 2, 4))).is(biome), "o bioma não mudou para " + biome.identifier());
    }
}
