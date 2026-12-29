package com.terracore.atlas;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Ignora pedidos do mesmo jogador feitos perto demais um do outro. */
final class RequestLimiter {
    private final int intervalTicks;
    private final Map<ServerPlayer, Integer> last = new WeakHashMap<>();

    RequestLimiter(int intervalTicks) {
        this.intervalTicks = intervalTicks;
    }

    boolean allows(ServerPlayer player) {
        int now = player.level().getServer().getTickCount();
        @Nullable Integer previous = this.last.get(player);
        if (previous != null && now - previous < this.intervalTicks) {
            return false;
        }
        this.last.put(player, now);
        return true;
    }
}
