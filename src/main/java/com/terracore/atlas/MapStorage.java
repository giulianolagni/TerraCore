package com.terracore.atlas;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Arquivos do mapa de um mundo: {@code <dimensão>/<camada>/<x>.<z>.tcmap}. As leituras e gravações demoram, então rodam
 * fora da thread do jogo; a classe não guarda nada além da pasta.
 */
public final class MapStorage {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Pattern FILE_NAME = Pattern.compile("(-?\\d{1,8})\\.(-?\\d{1,8})\\.tcmap");
    /** Não pode aparecer em um identificador, então separa o namespace e as pastas sem ambiguidade. */
    private static final char SEPARATOR = '~';

    private final Path root;

    public MapStorage(Path root) {
        this.root = root;
    }

    /** Pasta de um mundo. O nome só ajuda o jogador a reconhecê-la; quem a distingue é o identificador. */
    public static String folderName(@Nullable String worldName, UUID worldId) {
        String readable = worldName == null ? "server" : worldName.replaceAll("[^A-Za-z0-9_-]+", "_");
        return readable.substring(0, Math.min(readable.length(), 48)) + "-" + worldId;
    }

    public Path waypointFile() {
        return this.root.resolve("waypoints.json");
    }

    static String folderName(ResourceKey<Level> dimension) {
        Identifier id = dimension.identifier();
        return id.getNamespace() + SEPARATOR + id.getPath().replace('/', SEPARATOR);
    }

    static Optional<ResourceKey<Level>> dimensionOf(String folder) {
        int separator = folder.indexOf(SEPARATOR);
        return separator < 0 ? Optional.empty()
                : Optional.ofNullable(Identifier.tryBuild(folder.substring(0, separator), folder.substring(separator + 1).replace(SEPARATOR, '/')))
                        .map(id -> ResourceKey.create(Registries.DIMENSION, id));
    }

    private Path file(MapTileKey key) {
        return this.root.resolve(folderName(key.dimension())).resolve(MapLayers.folderName(key.layer())).resolve(key.x() + "." + key.z() + ".tcmap");
    }

    /** Vazio se o pedaço nunca foi explorado. Um arquivo estragado conta como inexplorado. */
    public Optional<MapRegion> read(MapTileKey key) {
        Path file = this.file(key);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(MapRegionCodec.decode(Files.readAllBytes(file)));
        } catch (IOException exception) {
            LOGGER.warn("Could not read the map region {}", file, exception);
            return Optional.empty();
        }
    }

    /** Grava em um arquivo ao lado e o troca pelo antigo, para uma queda no meio não estragar o mapa. */
    public void write(MapTileKey key, MapRegion region) {
        Path file = this.file(key);
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            Files.write(temporary, MapRegionCodec.encode(region));
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            LOGGER.warn("Could not save the map region {}", file, exception);
        }
    }

    /** Tudo o que já foi explorado neste mundo. */
    public List<MapTileKey> list() {
        List<MapTileKey> found = new ArrayList<>();
        if (!Files.isDirectory(this.root)) {
            return found;
        }
        try (Stream<Path> files = Files.walk(this.root, 3)) {
            files.forEach(file -> this.keyOf(file).ifPresent(found::add));
        } catch (IOException exception) {
            LOGGER.warn("Could not list the map in {}", this.root, exception);
        }
        return found;
    }

    private Optional<MapTileKey> keyOf(Path file) {
        Path relative = this.root.relativize(file);
        if (relative.getNameCount() != 3) {
            return Optional.empty();
        }
        Matcher name = FILE_NAME.matcher(relative.getFileName().toString());
        Optional<ResourceKey<Level>> dimension = dimensionOf(relative.getName(0).toString());
        Optional<Integer> layer = MapLayers.parseFolder(relative.getName(1).toString());
        return name.matches() && dimension.isPresent() && layer.isPresent()
                ? Optional.of(new MapTileKey(dimension.get(), layer.get(), Integer.parseInt(name.group(1)), Integer.parseInt(name.group(2))))
                : Optional.empty();
    }
}
