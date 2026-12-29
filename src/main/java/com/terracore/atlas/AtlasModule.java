package com.terracore.atlas;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.core.Landmarks;
import com.terracore.core.TerraCoreNetwork;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/** Registros do atlas e o que o servidor faz por ele. O mapa em si é desenhado e guardado só no cliente. */
public final class AtlasModule {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);

    public static final DeferredItem<CartographerCompassItem> CARTOGRAPHER_COMPASS =
            ITEMS.registerItem("cartographer_compass", CartographerCompassItem::new, properties -> properties.stacksTo(1));

    private AtlasModule() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(AtlasModule::fillCreativeTabs);
        modBus.addListener(AtlasModule::registerPayloads);
        NeoForge.EVENT_BUS.addListener(AtlasModule::onLogin);
        NeoForge.EVENT_BUS.addListener(AtlasModule::onServerTick);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(CARTOGRAPHER_COMPASS);
        }
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(TerraCoreNetwork.PROTOCOL_VERSION)
                .playToClient(AtlasSyncPayload.TYPE, AtlasSyncPayload.STREAM_CODEC)
                .playToServer(ShareWaypointPayload.TYPE, ShareWaypointPayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        WaypointSharing.share(player, payload.share());
                    }
                })
                .playToServer(MapTeleportPayload.TYPE, MapTeleportPayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        MapTeleport.request(player, payload);
                    }
                });
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (UUID owner : Landmarks.get(server).drainChanges()) {
            @Nullable ServerPlayer player = server.getPlayerList().getPlayer(owner);
            if (player != null) {
                sync(player);
            }
        }
    }

    private static void sync(ServerPlayer player) {
        Landmarks landmarks = Landmarks.get(player.level().getServer());
        PacketDistributor.sendToPlayer(player, new AtlasSyncPayload(landmarks.worldId(), landmarks.of(player.getUUID())));
    }

    public static boolean isEnabled() {
        return ServerConfig.SPEC.isLoaded() && ServerConfig.INSTANCE.atlas.isEnabled();
    }

    /** Se o servidor permite que este jogador veja o mapa agora. No modo imersivo, ele precisa da bússola no inventário. */
    public static boolean canUseMap(Player player, boolean compassRequiredByPlayer) {
        return isEnabled() && (!isCompassRequired(compassRequiredByPlayer)
                || player.getInventory().contains(stack -> stack.is(CARTOGRAPHER_COMPASS)));
    }

    /** O modo imersivo vale se o servidor ou o próprio jogador o ligou. */
    public static boolean isCompassRequired(boolean requiredByPlayer) {
        return requiredByPlayer || isEnabled() && ServerConfig.INSTANCE.atlas.requireCompass.getAsBoolean();
    }
}
