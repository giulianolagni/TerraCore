package com.terraviva.client;

import com.terraviva.config.ServerConfig;
import com.terraviva.health.VitalsPayload;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** Último estado do corpo recebido do servidor. */
final class ClientVitals {
    private static volatile @Nullable VitalsPayload latest;

    private ClientVitals() {
    }

    static void set(@Nullable VitalsPayload payload) {
        latest = payload;
    }

    /** O estado, ou nulo se ainda não chegou ou se não vale para o modo de jogo atual. */
    static @Nullable VitalsPayload get() {
        Minecraft minecraft = Minecraft.getInstance();
        boolean survival = minecraft.gameMode != null && minecraft.gameMode.canHurtPlayer();
        return survival && ServerConfig.SPEC.isLoaded() ? latest : null;
    }
}
