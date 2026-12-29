package com.terracore.guide;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Itens fixados pelo jogador, na ordem em que os fixou, em um arquivo JSON do cliente. Os de um mod que não está instalado
 * continuam no arquivo, para voltarem com ele.
 */
public final class Bookmarks {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final TypeToken<List<@Nullable String>> FORMAT = new TypeToken<>() {
    };

    private final Path file;
    private final List<Identifier> items = new ArrayList<>();

    private Bookmarks(Path file) {
        this.file = file;
    }

    /** Lê o arquivo. Se ele não existe ou está estragado, começa sem favoritos. */
    public static Bookmarks load(Path file) {
        Bookmarks bookmarks = new Bookmarks(file);
        if (Files.exists(file)) {
            try {
                @Nullable List<@Nullable String> ids = GSON.fromJson(Files.readString(file), FORMAT);
                if (ids != null) {
                    ids.stream().filter(Objects::nonNull).map(Identifier::tryParse).filter(Objects::nonNull).distinct().forEach(bookmarks.items::add);
                }
            } catch (IOException | JsonParseException exception) {
                LOGGER.warn("Could not read the recipe guide bookmarks in {}", file, exception);
            }
        }
        return bookmarks;
    }

    public List<Identifier> items() {
        return List.copyOf(this.items);
    }

    public boolean contains(Identifier item) {
        return this.items.contains(item);
    }

    /** Fixa o item, ou solta se já estiver fixado, e grava na hora. Devolve se ficou fixado. */
    public boolean toggle(Identifier item) {
        boolean pinned = !this.items.remove(item);
        if (pinned) {
            this.items.add(item);
        }
        this.save();
        return pinned;
    }

    /** Grava em um arquivo ao lado e o troca pelo antigo, para uma queda no meio não perder os favoritos. */
    private void save() {
        Path temporary = this.file.resolveSibling(this.file.getFileName() + ".tmp");
        try {
            Files.createDirectories(this.file.toAbsolutePath().getParent());
            Files.writeString(temporary, GSON.toJson(this.items.stream().map(Identifier::toString).toList()) + "\n");
            Files.move(temporary, this.file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            LOGGER.warn("Could not save the recipe guide bookmarks in {}", this.file, exception);
        }
    }
}
