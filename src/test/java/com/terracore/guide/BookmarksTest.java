package com.terracore.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BookmarksTest {
    private static final Identifier STONE = Identifier.withDefaultNamespace("stone");
    private static final Identifier FOREIGN = Identifier.fromNamespaceAndPath("missingmod", "gear");

    @TempDir
    private Path directory;
    private Path file;

    @BeforeEach
    void setUp() {
        this.file = this.directory.resolve("config/bookmarks.json");
    }

    @Test
    void pinsSurviveARestartInOrder() throws IOException {
        Bookmarks bookmarks = Bookmarks.load(this.file);
        assertEquals(List.of(), bookmarks.items());
        assertTrue(bookmarks.toggle(FOREIGN));
        assertTrue(bookmarks.toggle(STONE));
        assertEquals(List.of(FOREIGN, STONE), Bookmarks.load(this.file).items());
        assertTrue(JsonParser.parseString(Files.readString(this.file)).isJsonArray());
        try (var files = Files.list(this.file.getParent())) {
            assertEquals(1, files.count(), "sobrou o arquivo temporário");
        }
    }

    @Test
    void pinningAgainReleasesTheItem() {
        Bookmarks bookmarks = Bookmarks.load(this.file);
        bookmarks.toggle(STONE);
        assertTrue(bookmarks.contains(STONE));
        assertFalse(bookmarks.toggle(STONE));
        assertFalse(bookmarks.contains(STONE));
        assertEquals(List.of(), Bookmarks.load(this.file).items());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "{}", "[", "[1, {}]", "not json"})
    void brokenFilesDoNotCrash(String text) throws IOException {
        Files.createDirectories(this.file.getParent());
        Files.writeString(this.file, text);
        Bookmarks bookmarks = Bookmarks.load(this.file);
        bookmarks.items().forEach(item -> assertFalse(item.getPath().isEmpty()));
        bookmarks.toggle(STONE);
        assertTrue(Bookmarks.load(this.file).contains(STONE));
    }

    @Test
    void badEntriesAreSkipped() throws IOException {
        Files.createDirectories(this.file.getParent());
        Files.writeString(this.file, "[\"minecraft:stone\", null, \"Not An Id!\", \"minecraft:stone\", \"missingmod:gear\"]");
        assertEquals(List.of(STONE, FOREIGN), Bookmarks.load(this.file).items());
    }
}
