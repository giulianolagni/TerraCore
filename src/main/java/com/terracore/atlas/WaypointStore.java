package com.terracore.atlas;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terracore.core.Landmarks.Landmark;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Marcadores de um jogador em um mundo, num arquivo JSON do cliente. Toda mudança é gravada na hora. */
public final class WaypointStore {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** A posição da morte vista pelo cliente e a informada pelo servidor diferem em até alguns blocos. */
    private static final int SAME_DEATH_DISTANCE = 3;

    private final Path file;
    private final Map<UUID, Waypoint> waypoints = new LinkedHashMap<>();
    /** Marcadores automáticos apagados pelo jogador, que não voltam enquanto a tenda ou o trenó continuar no lugar. */
    private final Set<UUID> dismissed = new HashSet<>();
    /** Última morte cujo marcador já saiu do mapa. O servidor a repete a cada login. */
    private @Nullable GlobalPos settledDeath;

    private WaypointStore(Path file) {
        this.file = file;
    }

    /** Lê o arquivo. Um arquivo estragado é posto de lado, para o jogador poder consertá-lo, e o atlas começa vazio. */
    public static WaypointStore load(Path file) {
        WaypointStore store = new WaypointStore(file);
        if (Files.exists(file)) {
            try {
                JsonElement json = JsonParser.parseString(Files.readString(file));
                Contents contents = Contents.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(JsonParseException::new);
                contents.waypoints.forEach(waypoint -> store.waypoints.put(waypoint.id(), waypoint));
                store.dismissed.addAll(contents.dismissed);
                store.settledDeath = contents.settledDeath.orElse(null);
            } catch (IOException | JsonParseException exception) {
                LOGGER.warn("Could not read the waypoints in {}", file, exception);
                store.setAside();
            }
        }
        return store;
    }

    private void setAside() {
        try {
            Files.move(this.file, this.file.resolveSibling(this.file.getFileName() + ".corrupt"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            LOGGER.warn("Could not set aside the waypoints in {}", this.file, exception);
        }
    }

    /** Todos, na ordem em que foram criados. */
    public List<Waypoint> all() {
        return List.copyOf(this.waypoints.values());
    }

    public Optional<Waypoint> get(UUID id) {
        return Optional.ofNullable(this.waypoints.get(id));
    }

    /** Cria o marcador ou troca o de mesmo identificador. */
    public void put(Waypoint waypoint) {
        if (!waypoint.equals(this.waypoints.put(waypoint.id(), waypoint))) {
            this.save();
        }
    }

    /** Apaga um marcador a pedido do jogador. */
    public boolean remove(UUID id) {
        @Nullable Waypoint removed = this.waypoints.remove(id);
        if (removed == null) {
            return false;
        }
        switch (removed.kind()) {
            case DEATH -> this.settledDeath = removed.location();
            case TENT, SLED -> this.dismissed.add(id);
            case CUSTOM -> {
            }
        }
        this.save();
        return true;
    }

    /** Guarda um marcador recebido no chat. Devolve falso se já existe um igual, para um segundo clique não o repetir. */
    public boolean addShared(WaypointShare share) {
        if (this.waypoints.values().stream().anyMatch(waypoint -> WaypointShare.of(waypoint).equals(share))) {
            return false;
        }
        this.put(share.toWaypoint());
        return true;
    }

    /**
     * Marca a última morte, no lugar da anterior.
     *
     * @param justDied se o jogador acabou de morrer. Senão é o servidor repetindo a última morte, que não volta ao mapa
     *                 depois que o marcador dela saiu
     * @return se o marcador é novo
     */
    public boolean recordDeath(GlobalPos location, boolean justDied) {
        if (!justDied && this.settledDeath != null && isSameDeath(this.settledDeath, location)) {
            return false;
        }
        Optional<Waypoint> previous = this.lastDeath();
        if (previous.isPresent()) {
            if (isSameDeath(previous.get().location(), location)) {
                return false;
            }
            this.waypoints.remove(previous.get().id());
            this.settledDeath = previous.get().location();
        }
        this.put(Waypoint.automatic(UUID.randomUUID(), Waypoint.Kind.DEATH, location));
        return true;
    }

    public Optional<Waypoint> lastDeath() {
        return this.waypoints.values().stream().filter(waypoint -> waypoint.kind() == Waypoint.Kind.DEATH).findFirst();
    }

    private static boolean isSameDeath(GlobalPos first, GlobalPos second) {
        return first.isCloseEnough(second.dimension(), second.pos(), SAME_DEATH_DISTANCE);
    }

    /**
     * Iguala os marcadores de tenda e trenó à lista do servidor. O que o jogador mudou neles, como o nome e a cor, fica;
     * só a posição acompanha.
     */
    public void syncLandmarks(List<Landmark> landmarks) {
        Set<UUID> present = landmarks.stream().map(Landmark::id).collect(Collectors.toSet());
        boolean changed = this.dismissed.retainAll(present);
        changed |= this.waypoints.values().removeIf(waypoint -> isLandmark(waypoint) && !present.contains(waypoint.id()));
        for (Landmark landmark : landmarks) {
            if (this.dismissed.contains(landmark.id())) {
                continue;
            }
            @Nullable Waypoint known = this.waypoints.get(landmark.id());
            Waypoint updated = known != null ? known.withLocation(landmark.pos())
                    : Waypoint.automatic(landmark.id(), kindOf(landmark), landmark.pos());
            changed |= !updated.equals(this.waypoints.put(landmark.id(), updated));
        }
        if (changed) {
            this.save();
        }
    }

    private static boolean isLandmark(Waypoint waypoint) {
        return waypoint.kind() == Waypoint.Kind.TENT || waypoint.kind() == Waypoint.Kind.SLED;
    }

    private static Waypoint.Kind kindOf(Landmark landmark) {
        return switch (landmark.kind()) {
            case TENT -> Waypoint.Kind.TENT;
            case SLED -> Waypoint.Kind.SLED;
        };
    }

    /** Grava em um arquivo ao lado e o troca pelo antigo, para uma queda no meio não perder os marcadores. */
    private void save() {
        Contents contents = new Contents(this.all(), new ArrayList<>(this.dismissed), Optional.ofNullable(this.settledDeath));
        Path temporary = this.file.resolveSibling(this.file.getFileName() + ".tmp");
        try {
            JsonElement json = Contents.CODEC.encodeStart(JsonOps.INSTANCE, contents).getOrThrow(JsonParseException::new);
            Files.createDirectories(this.file.toAbsolutePath().getParent());
            Files.writeString(temporary, GSON.toJson(json) + "\n");
            Files.move(temporary, this.file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | JsonParseException exception) {
            LOGGER.warn("Could not save the waypoints in {}", this.file, exception);
        }
    }

    private record Contents(List<Waypoint> waypoints, List<UUID> dismissed, Optional<GlobalPos> settledDeath) {
        private static final Codec<Contents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Waypoint.CODEC.listOf().fieldOf("waypoints").forGetter(Contents::waypoints),
                UUIDUtil.STRING_CODEC.listOf().optionalFieldOf("dismissed", List.of()).forGetter(Contents::dismissed),
                GlobalPos.CODEC.optionalFieldOf("settled_death").forGetter(Contents::settledDeath)
        ).apply(instance, Contents::new));
    }
}
