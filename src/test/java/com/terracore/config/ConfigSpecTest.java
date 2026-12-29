package com.terracore.config;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.terracore.config.section.ConfigSection;
import com.terracore.disaster.DisasterType;
import com.terracore.season.Season;
import com.terracore.season.SeasonPhase;
import com.terracore.season.SubSeason;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Verifica a estrutura das specs, sem depender de arquivos de config carregados. */
class ConfigSpecTest {
    private static final List<String> SERVER_SECTIONS = List.of("season", "climate", "shelter", "food", "agriculture",
            "forge", "disaster", "thermal", "engineering", "ecology", "health", "livestock", "village", "expedition",
            "atlas");
    /** Regras que não pertencem a um módulo, sem toggle nem multiplicador. */
    private static final String GENERAL_SECTION = "server";
    private static final List<String> CLIENT_SECTIONS = List.of("hud", "visual", "lens", "recipes", "map", "minimap", "waypoints");

    @Test
    void everyModuleHasItsSection() {
        assertEquals(SERVER_SECTIONS, ServerConfig.INSTANCE.sections().stream().map(ConfigSection::name).toList());
        assertEquals(CLIENT_SECTIONS, ClientConfig.INSTANCE.sections().stream().map(ConfigSection::name).toList());
        assertEquals(Stream.concat(Stream.of(GENERAL_SECTION), SERVER_SECTIONS.stream()).collect(Collectors.toSet()),
                ServerConfig.SPEC.getSpec().valueMap().keySet());
        assertEquals(Set.copyOf(CLIENT_SECTIONS), ClientConfig.SPEC.getSpec().valueMap().keySet());
    }

    @Test
    void everySectionHasToggleAndNumericOption() {
        for (ModConfigSpec spec : List.of(ServerConfig.SPEC, ClientConfig.SPEC)) {
            for (Map.Entry<String, Object> section : spec.getValues().valueMap().entrySet()) {
                if (section.getKey().equals(GENERAL_SECTION)) {
                    continue;
                }
                Map<String, Object> options = ((UnmodifiableConfig) section.getValue()).valueMap();
                var toggle = (ModConfigSpec.BooleanValue) options.get("enabled");
                assertNotNull(toggle, section.getKey() + " sem toggle");
                assertEquals(true, toggle.getDefault(), section.getKey() + " deve vir ativado");
                assertTrue(options.values().stream().anyMatch(ModConfigSpec.DoubleValue.class::isInstance),
                        section.getKey() + " sem multiplicador");
            }
        }
    }

    @Test
    void defaultsSatisfyTheSpec() {
        for (ModConfigSpec spec : List.of(ServerConfig.SPEC, ClientConfig.SPEC)) {
            CommentedConfig config = CommentedConfig.inMemory();
            assertTrue(correct(spec, config) > 0, "um arquivo vazio deve receber os valores padrão");
            assertTrue(spec.isCorrect(config), "os valores padrão devem ser válidos");
        }
    }

    @Test
    void outOfRangeValuesAreCorrected() {
        CommentedConfig config = CommentedConfig.inMemory();
        ServerConfig.SPEC.correct(config);
        config.set("season.daysPerSeason", 0);
        config.set("food.spoilageRateMultiplier", -1.0);
        assertEquals(2, correct(ServerConfig.SPEC, config));
        assertTrue(config.getInt("season.daysPerSeason") >= 1);
        assertTrue(config.<Double>get("food.spoilageRateMultiplier") >= 0.0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en_us", "pt_br"})
    void everyOptionIsTranslated(String language) throws IOException {
        JsonObject translations = readLanguage(language);
        List<String> missing = new ArrayList<>();
        for (ModConfigSpec spec : List.of(ServerConfig.SPEC, ClientConfig.SPEC)) {
            forEachTranslationKey(spec, (path, key) -> {
                assertEquals("terracore.configuration." + path, key);
                for (String required : List.of(key, key + ".tooltip")) {
                    if (!translations.has(required)) {
                        missing.add(required);
                    }
                }
            });
        }
        assertTrue(missing.isEmpty(), () -> language + " sem tradução para " + missing);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en_us", "pt_br"})
    void everyNameIsTranslated(String language) throws IOException {
        JsonObject translations = readLanguage(language);
        Stream.<TranslatableEnum[]>of(DisasterType.values(), Season.values(), SubSeason.values(), SeasonPhase.values()).flatMap(Stream::of).forEach(value -> {
            String key = ((TranslatableContents) value.getTranslatedName().getContents()).getKey();
            assertTrue(translations.has(key), () -> language + " sem tradução para " + key);
        });
    }

    @Test
    void languagesHaveTheSameKeys() throws IOException {
        assertEquals(readLanguage("en_us").keySet(), readLanguage("pt_br").keySet());
    }

    @Test
    void englishTooltipsMatchTheTomlComments() throws IOException {
        JsonObject english = readLanguage("en_us");
        Map<String, String> comments = new TreeMap<>();
        for (ModConfigSpec spec : List.of(ServerConfig.SPEC, ClientConfig.SPEC)) {
            for (Map.Entry<String, Object> section : spec.getSpec().valueMap().entrySet()) {
                ((UnmodifiableConfig) section.getValue()).valueMap().forEach((name, value) ->
                        comments.put(section.getKey() + "." + name, ((ModConfigSpec.ValueSpec) value).getComment()));
            }
        }
        assertAll(comments.entrySet().stream().map(entry -> () -> {
            String tooltip = english.get("terracore.configuration." + entry.getKey() + ".tooltip").getAsString();
            // A spec acrescenta a faixa de valores ao comentário; o texto escrito por nós vem primeiro.
            assertTrue(entry.getValue().startsWith(tooltip), entry.getKey());
        }));
    }

    /** Corrige a config e devolve quantos valores mudaram. */
    private static int correct(ModConfigSpec spec, CommentedConfig config) {
        return spec.correct(config, (action, path, incorrectValue, correctedValue) -> {
        });
    }

    private static void forEachTranslationKey(ModConfigSpec spec, BiConsumer<String, String> visitor) {
        for (Map.Entry<String, Object> section : spec.getSpec().valueMap().entrySet()) {
            visitor.accept(section.getKey(), spec.getLevelTranslationKey(List.of(section.getKey())));
            ((UnmodifiableConfig) section.getValue()).valueMap().forEach((name, value) ->
                    visitor.accept(section.getKey() + "." + name, ((ModConfigSpec.ValueSpec) value).getTranslationKey()));
        }
    }

    private static JsonObject readLanguage(String language) throws IOException {
        String path = "/assets/terracore/lang/" + language + ".json";
        try (var stream = ServerConfig.class.getResourceAsStream(path)) {
            assertNotNull(stream, path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
