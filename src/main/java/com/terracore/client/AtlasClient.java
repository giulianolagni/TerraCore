package com.terracore.client;

import com.terracore.atlas.AtlasModule;
import com.terracore.atlas.AtlasSyncPayload;
import com.terracore.atlas.Waypoint;
import com.terracore.atlas.WaypointIcon;
import com.terracore.atlas.WaypointShare;
import com.terracore.config.ClientConfig;
import com.terracore.config.section.MinimapConfig;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.jspecify.annotations.Nullable;

/** Liga o atlas ao jogo: a sessão do mundo atual, as teclas, os avisos de chunk e o comando que guarda um marcador do chat. */
final class AtlasClient {
    private static final double ZOOM_STEP = 1.25;

    private static @Nullable AtlasSession session;
    /** Se o servidor permite o atlas e, no modo imersivo, o jogador carrega a bússola. */
    private static boolean permitted;

    private AtlasClient() {
    }

    static void register(IEventBus gameBus) {
        gameBus.addListener((ChunkEvent.Load event) -> {
            if (session != null && event.getLevel() instanceof ClientLevel level) {
                session.capture().onChunkChanged(level, event.getChunk().getPos().x(), event.getChunk().getPos().z());
            }
        });
        gameBus.addListener((ChunkEvent.Unload event) -> {
            if (session != null && event.getLevel() instanceof ClientLevel level) {
                session.capture().onChunkUnloaded(level, event.getChunk().getPos().x(), event.getChunk().getPos().z());
            }
        });
        gameBus.addListener((AddSectionGeometryEvent event) -> {
            if (session != null && event.getLevel() instanceof ClientLevel level) {
                session.capture().onChunkChanged(level, SectionPos.blockToSectionCoord(event.getSectionOrigin().getX()),
                        SectionPos.blockToSectionCoord(event.getSectionOrigin().getZ()));
            }
        });
        gameBus.addListener(AtlasClient::registerCommand);
    }

    static @Nullable AtlasSession session() {
        return session;
    }

    static boolean canUseMap() {
        return permitted && session != null && ClientConfig.INSTANCE.map.isEnabled();
    }

    /** Os marcadores não dependem do mapa: funcionam com ele desligado. */
    static boolean canUseWaypoints() {
        return permitted && session != null && ClientConfig.INSTANCE.waypoints.isEnabled();
    }

    static void receive(AtlasSyncPayload payload) {
        if (session != null && !session.worldId().equals(payload.worldId())) {
            clear();
        }
        if (session == null) {
            session = AtlasSession.open(Minecraft.getInstance(), payload.worldId());
        }
        session.sync(payload);
    }

    static void clear() {
        if (session != null) {
            session.close();
            session = null;
        }
        permitted = false;
        MapRadar.clear();
        MinimapHud.clear();
    }

    static void tick(Minecraft minecraft, ClientLevel level) {
        @Nullable LocalPlayer player = minecraft.player;
        if (player == null || session == null) {
            return;
        }
        permitted = AtlasModule.canUseMap(player, ClientConfig.INSTANCE.map.requireCompass.getAsBoolean());
        session.tick(minecraft, level, player, canUseMap());
        MapRadar.tick(level, player);
        handleKeys(minecraft, player, session);
    }

    private static void handleKeys(Minecraft minecraft, LocalPlayer player, AtlasSession atlas) {
        MinimapConfig minimap = ClientConfig.INSTANCE.minimap;
        while (TerraCoreKeys.OPEN_MAP.consumeClick()) {
            openMap();
        }
        while (TerraCoreKeys.NEW_WAYPOINT.consumeClick()) {
            if (canUseWaypoints()) {
                minecraft.gui.setScreen(WaypointEditScreen.create(atlas, GlobalPos.of(player.level().dimension(), player.blockPosition())));
            } else {
                player.sendOverlayMessage(unavailable(ClientConfig.INSTANCE.waypoints.isEnabled(), "terracore.waypoint.disabled"));
            }
        }
        while (TerraCoreKeys.TOGGLE_MINIMAP.consumeClick()) {
            toggle(player, minimap.enabled, "terracore.map.minimap_on", "terracore.map.minimap_off");
        }
        while (TerraCoreKeys.TOGGLE_MARKERS.consumeClick()) {
            toggle(player, ClientConfig.INSTANCE.waypoints.showInWorld, "terracore.waypoint.markers_on", "terracore.waypoint.markers_off");
        }
        while (TerraCoreKeys.ZOOM_IN.consumeClick()) {
            zoomTo(minimap.zoom.getAsDouble() * ZOOM_STEP);
        }
        while (TerraCoreKeys.ZOOM_OUT.consumeClick()) {
            zoomTo(minimap.zoom.getAsDouble() / ZOOM_STEP);
        }
        while (TerraCoreKeys.CYCLE_ZOOM.consumeClick()) {
            zoomTo(MinimapMath.nextZoom(minimap.zoom.getAsDouble()));
        }
    }

    private static void toggle(LocalPlayer player, ModConfigSpec.BooleanValue option, String on, String off) {
        boolean enabled = !option.getAsBoolean();
        option.set(enabled);
        option.save();
        player.sendOverlayMessage(Component.translatable(enabled ? on : off));
    }

    private static void zoomTo(double zoom) {
        ModConfigSpec.DoubleValue option = ClientConfig.INSTANCE.minimap.zoom;
        option.set(Math.clamp(zoom, MinimapConfig.MIN_ZOOM, MinimapConfig.MAX_ZOOM));
        option.save();
    }

    /** Abre o mapa, ou explica por que ele não está disponível. */
    static void openMap() {
        Minecraft minecraft = Minecraft.getInstance();
        if (session != null && canUseMap()) {
            minecraft.gui.setScreen(new WorldMapScreen(session));
        } else if (minecraft.player != null) {
            minecraft.player.sendOverlayMessage(unavailable(ClientConfig.INSTANCE.map.isEnabled(), "terracore.map.disabled"));
        }
    }

    private static Component unavailable(boolean enabledByPlayer, String disabledKey) {
        return Component.translatable(enabledByPlayer && AtlasModule.isEnabled() ? "terracore.map.needs_compass" : disabledKey);
    }

    /** O botão de um convite no chat roda este comando, que só existe no cliente. */
    private static void registerCommand(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(WaypointShare.COMMAND).then(
                Commands.argument("waypoint", StringArgument.greedyString()).executes(context -> {
                    Optional<WaypointShare> share = WaypointShare.parse(StringArgument.getString(context, "waypoint"));
                    if (share.isEmpty()) {
                        context.getSource().sendFailure(Component.translatable("terracore.waypoint.share.invalid"));
                        return 0;
                    }
                    if (session == null || !ClientConfig.INSTANCE.waypoints.isEnabled()) {
                        context.getSource().sendFailure(Component.translatable("terracore.waypoint.disabled"));
                        return 0;
                    }
                    Component name = share.get().toWaypoint().displayName();
                    boolean added = session.waypoints().addShared(share.get());
                    context.getSource().sendSuccess(() -> Component.translatable(added ? "terracore.waypoint.share.saved"
                            : "terracore.waypoint.share.known", name), false);
                    return added ? 1 : 0;
                })));
    }

    /** Rascunho de um marcador novo, com o ícone e a cor sugeridos. */
    static Waypoint draft(GlobalPos location) {
        return Waypoint.custom("", WaypointIcon.HOME, WaypointIcon.HOME.color(), location);
    }
}
