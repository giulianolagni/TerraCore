package com.terracore.guide;

import com.mojang.logging.LogUtils;
import com.terracore.config.ServerConfig;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Envia o índice a quem entra e a todos depois de um {@code /reload}. Ele é montado uma vez e guardado já em bytes. */
final class GuideSync {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** A config pode ser recarregada em outra thread. */
    private static volatile @Nullable List<RecipeIndexPayload> parts;

    private GuideSync() {
    }

    static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            parts = null;
        }
        event.getRelevantPlayers().forEach(GuideSync::send);
    }

    /** O índice depende dos módulos ligados e das velocidades da config. Quem entrar depois recebe o novo. */
    static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == ServerConfig.SPEC) {
            parts = null;
        }
    }

    static void onServerStopped(ServerStoppedEvent event) {
        parts = null;
    }

    private static void send(ServerPlayer player) {
        if (player.connection.hasChannel(RecipeIndexPayload.TYPE)) {
            parts(player.level().getServer()).forEach(part -> PacketDistributor.sendToPlayer(player, part));
        }
    }

    private static List<RecipeIndexPayload> parts(MinecraftServer server) {
        @Nullable List<RecipeIndexPayload> known = parts;
        if (known != null) {
            return known;
        }
        List<GuideRecipe> recipes = GuideBuilder.build(server.overworld());
        byte[] bytes = GuideCodec.encode(server.registryAccess(), recipes);
        LOGGER.debug("Recipe guide index: {} pages, {} bytes", recipes.size(), bytes.length);
        List<RecipeIndexPayload> built = RecipeIndexPayload.split(bytes, RecipeIndexPayload.MAX_PART_BYTES);
        parts = built;
        return built;
    }
}
