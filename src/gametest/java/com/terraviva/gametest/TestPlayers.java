package com.terraviva.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Jogadores de teste que recebem ticks do servidor. */
final class TestPlayers {
    private TestPlayers() {
    }

    static GameTestPlayer survivalAt(ExtendedGameTestHelper helper, BlockPos pos) {
        GameTestPlayer player = helper.makeTickingMockServerPlayerInLevel(GameType.SURVIVAL);
        Vec3 feet = Vec3.atBottomCenterOf(helper.absolutePos(pos));
        player.setPos(feet.x, feet.y, feet.z);
        return player;
    }
}
