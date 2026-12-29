package com.terracore.core;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.terracore.TerraCore;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.SharedConstants;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.tags.TagFile;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.trading.TradeSet;
import net.neoforged.neoforge.registries.RegistryManager;
import net.neoforged.neoforge.registries.datamaps.DataMapFile;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Os exemplos do DATAPACKS.md funcionam ao serem copiados, e o guia cita todo data map e toda tag do mod. */
@ExtendWith(EphemeralTestServerProvider.class)
class DatapackGuideTest {
    /** O caminho do arquivo, sozinho em uma linha, e o exemplo logo abaixo. */
    private static final Pattern EXAMPLE = Pattern.compile("(?ms)^`((?:data/|pack\\.mcmeta)[^`]*)`\\n\\n```json\\n(.*?)^```$");
    private static final Pattern JSON_BLOCK = Pattern.compile("(?m)^```json$");
    private static final Pattern DATA_FILE = Pattern.compile("data/([a-z_]+)/(data_maps|tags|recipe|trade_set)/(.+)\\.json");

    private static String guide;
    private static List<Example> examples;

    private record Example(String path, String json) {
    }

    @BeforeAll
    static void read() throws IOException {
        guide = Files.readString(AssetPack.projectRoot().resolve("DATAPACKS.md"));
        examples = EXAMPLE.matcher(guide).results().map(match -> new Example(match.group(1), match.group(2))).toList();
    }

    @Test
    void examplesLoad(MinecraftServer server) {
        assertEquals(JSON_BLOCK.matcher(guide).results().count(), examples.size(), "há um exemplo sem o caminho do arquivo");
        RegistryOps<JsonElement> ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        assertAll(examples.stream().map(example -> () -> load(ops, example)));
    }

    private static void load(RegistryOps<JsonElement> ops, Example example) {
        JsonElement json = JsonParser.parseString(example.json);
        if (example.path.equals("pack.mcmeta")) {
            var pack = AssetPack.parse(example.path, json.getAsJsonObject().get("pack"), PackMetadataSection.SERVER_TYPE.codec());
            assertTrue(pack.supportedFormats().isValueInRange(SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA)), "o formato do pacote mudou");
            return;
        }
        var file = DATA_FILE.matcher(example.path);
        assertTrue(file.matches(), example.path);
        switch (file.group(2)) {
            case "data_maps" -> {
                String[] parts = file.group(3).split("/", 2);
                Identifier id = Identifier.fromNamespaceAndPath(file.group(1), parts[1]);
                if (parts[0].equals("block")) {
                    loadDataMap(ops, example, json, Registries.BLOCK, id);
                } else {
                    loadDataMap(ops, example, json, Registries.ITEM, id);
                }
            }
            case "tags" -> {
                TagFile.CODEC.parse(ops, json).getOrThrow(message -> new AssertionError(example.path + ": " + message));
                assertNotNull(TerraCore.class.getResource("/" + example.path), "o mod não tem a tag " + example.path);
            }
            case "recipe" -> Recipe.DIRECT_CODEC.parse(ops, json).getOrThrow(message -> new AssertionError(example.path + ": " + message));
            default -> {
                TradeSet.CODEC.parse(ops, json).getOrThrow(message -> new AssertionError(example.path + ": " + message));
                assertNotNull(TerraCore.class.getResource("/" + example.path), "o mod não tem as trocas " + example.path);
            }
        }
    }

    private static <R> void loadDataMap(RegistryOps<JsonElement> ops, Example example, JsonElement json, ResourceKey<Registry<R>> registry, Identifier id) {
        DataMapType<R, ?> type = RegistryManager.getDataMap(registry, id);
        assertNotNull(type, "não existe o data map de " + example.path);
        DataMapFile.codec(registry, type).parse(ops, json).getOrThrow(message -> new AssertionError(example.path + ": " + message));
    }

    @Test
    void everyDataMapAndTagIsDocumented() {
        List<String> missing = new ArrayList<>();
        RegistryManager.getDataMaps().values().forEach(types -> types.keySet().stream().filter(id -> id.getNamespace().equals(TerraCore.MOD_ID))
                .filter(id -> !guide.contains("`" + id + "`") && examples.stream().noneMatch(example -> example.path.endsWith("/" + id.getPath() + ".json")))
                .forEach(id -> missing.add("data map " + id)));
        for (String registry : List.of("block", "item", "entity_type", "worldgen/biome")) {
            AssetPack.list("data/terracore/tags/" + registry, ".json").stream().map(file -> "terracore:" + file.substring(0, file.length() - ".json".length()))
                    .filter(tag -> !guide.contains("`" + tag + "`")).forEach(tag -> missing.add("tag " + registry + " " + tag));
        }
        assertEquals(List.of(), missing);
    }
}
