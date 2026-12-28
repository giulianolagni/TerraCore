package com.terracore.disaster;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/** Jogadores em volta dos quais os eventos mudam o mundo. Longe deles nada acontece, como com os raios do jogo. */
final class Witnesses {
    private Witnesses() {
    }

    static List<ServerPlayer> of(ServerLevel level) {
        return level.players().stream().filter(player -> !player.isSpectator()).toList();
    }

    /** Um jogador por região, para que um grupo reunido não atraia mais raios ou incêndios que um só. */
    static List<ServerPlayer> onePerRegion(List<ServerPlayer> players, double regionSize) {
        List<ServerPlayer> chosen = new ArrayList<>();
        for (ServerPlayer player : players) {
            if (chosen.stream().noneMatch(other -> horizontalDistance(player, other) < regionSize)) {
                chosen.add(player);
            }
        }
        return chosen;
    }

    private static double horizontalDistance(Entity first, Entity second) {
        return Math.hypot(first.getX() - second.getX(), first.getZ() - second.getZ());
    }

    static BlockPos randomColumn(ServerPlayer center, int range, RandomSource random) {
        return center.blockPosition().offset(random.nextIntBetweenInclusive(-range, range), 0, random.nextIntBetweenInclusive(-range, range));
    }
}
