package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.atlas.AtlasSyncPayload;
import com.terracore.atlas.MapStorage;
import com.terracore.atlas.Waypoint;
import com.terracore.atlas.WaypointStore;
import com.terracore.config.ClientConfig;
import com.terracore.config.section.WaypointConfig;
import com.terracore.season.SeasonState;
import com.terracore.season.Seasons;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.GlobalPos;
import net.minecraft.util.Util;
import net.minecraft.util.thread.ConsecutiveExecutor;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/** O atlas aberto do mundo em que o jogador está: o mapa, os marcadores e as texturas. */
final class AtlasSession {
    /** Passos de cor por ano, os mesmos das folhas no mundo. */
    private static final int STEPS_PER_YEAR = 96;
    /** Ao renascer, o jogador passa alguns instantes na posição antiga, e o marcador da morte sairia na hora. */
    private static final int SETTLE_TICKS = 20;

    private final UUID worldId;
    private final MapTextures textures = new MapTextures();
    private final MapTiles tiles;
    private final MapCapture capture;
    private final WaypointStore waypoints;

    private boolean dead;
    private boolean sawLastDeath;
    private Optional<GlobalPos> lastDeath = Optional.empty();

    private AtlasSession(UUID worldId, MapStorage storage, Executor game) {
        this.worldId = worldId;
        this.tiles = new MapTiles(storage, new FileThread(), game, this.textures::onChunkChanged);
        this.capture = new MapCapture(this.tiles);
        this.waypoints = WaypointStore.load(storage.waypointFile());
    }

    /** Fila de arquivos do mapa. O jogo espera as tarefas dela ao fechar. */
    private static final class FileThread implements Executor {
        private final ConsecutiveExecutor queue = new ConsecutiveExecutor(Util.ioPool(), "terracore-atlas");

        @Override
        public void execute(Runnable task) {
            this.queue.schedule(task);
        }
    }

    static AtlasSession open(Minecraft minecraft, UUID worldId) {
        @Nullable String worldName = minecraft.getSingleplayerServer() == null ? null
                : minecraft.getSingleplayerServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString();
        Path root = minecraft.gameDirectory.toPath().resolve(TerraCore.MOD_ID).resolve("atlas").resolve(MapStorage.folderName(worldName, worldId));
        return new AtlasSession(worldId, new MapStorage(root), minecraft);
    }

    UUID worldId() {
        return this.worldId;
    }

    MapTiles tiles() {
        return this.tiles;
    }

    MapTextures textures() {
        return this.textures;
    }

    MapCapture capture() {
        return this.capture;
    }

    WaypointStore waypoints() {
        return this.waypoints;
    }

    void sync(AtlasSyncPayload payload) {
        this.waypoints.syncLandmarks(payload.landmarks());
    }

    /** Os marcadores que a config deixa existir, inclusive os que o jogador escondeu. */
    List<Waypoint> enabledWaypoints() {
        WaypointConfig config = ClientConfig.INSTANCE.waypoints;
        return !config.isEnabled() ? List.of() : this.waypoints.all().stream().filter(waypoint -> switch (waypoint.kind()) {
            case CUSTOM -> true;
            case DEATH -> config.deathMarker.getAsBoolean();
            case TENT -> config.campMarker.getAsBoolean();
            case SLED -> config.sledMarker.getAsBoolean();
        }).toList();
    }

    void tick(Minecraft minecraft, ClientLevel level, LocalPlayer player, boolean canUseMap) {
        this.textures.tick();
        this.textures.setLook(look(Seasons.get(level)), STEPS_PER_YEAR);
        this.tiles.tick();
        if (canUseMap) {
            this.capture.tick(minecraft, level, player);
        }
        this.followDeaths(level, player);
    }

    private static MapTextures.Look look(SeasonState state) {
        ClientConfig config = ClientConfig.INSTANCE;
        double relief = config.map.reliefStrength.getAsDouble();
        if (!state.active() || !config.map.seasonalColors.getAsBoolean() || !config.visual.isEnabled()) {
            return new MapTextures.Look(relief, 0, 0);
        }
        return new MapTextures.Look(relief, (int) (state.date().yearProgress() * STEPS_PER_YEAR), config.visual.seasonalTintMultiplier.getAsDouble());
    }

    /**
     * Marca a última morte. A do próprio cliente vem na hora; a informada pelo servidor cobre quem morreu e renasceu entre
     * dois ticks ou jogou de outro computador.
     */
    private void followDeaths(ClientLevel level, LocalPlayer player) {
        WaypointConfig config = ClientConfig.INSTANCE.waypoints;
        boolean dying = player.isDeadOrDying();
        boolean marking = config.isEnabled() && config.deathMarker.getAsBoolean();
        if (dying && !this.dead && marking) {
            this.waypoints.recordDeath(GlobalPos.of(level.dimension(), player.blockPosition()), true);
        }
        this.dead = dying;
        Optional<GlobalPos> informed = player.getLastDeathLocation();
        if (informed.isPresent() && !informed.equals(this.lastDeath) && marking) {
            this.waypoints.recordDeath(informed.get(), this.sawLastDeath);
        }
        this.lastDeath = informed;
        this.sawLastDeath = true;
        if (!dying && marking && config.removeDeathOnArrival.getAsBoolean() && player.tickCount > SETTLE_TICKS) {
            this.waypoints.lastDeath().filter(death -> death.dimension() == level.dimension()
                    && death.pos().closerToCenterThan(player.position(), config.arrivalDistance.getAsInt()))
                    .ifPresent(death -> this.waypoints.remove(death.id()));
        }
    }

    void close() {
        this.tiles.close();
        this.textures.close();
    }
}
