package com.terracore.lang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.terracore.TerraCore;
import com.terracore.atlas.WaypointIcon;
import com.terracore.client.HudAnchor;
import com.terracore.client.HudChatBehavior;
import com.terracore.client.HydrationStyle;
import com.terracore.client.MinimapShape;
import java.io.IOException;
import java.io.StringReader;
import java.net.URISyntaxException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.neoforge.common.TranslatableEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** O mod inteiro em inglês e português: arquivos íntegros, com as mesmas chaves, e nenhum texto fixo no código. */
class LanguageFilesTest {
    private static final String ENGLISH = "en_us";
    private static final String PORTUGUESE = "pt_br";

    /** Textos iguais nos dois idiomas de propósito: siglas, unidades e palavras que o português também usa. */
    private static final Set<String> SAME_IN_BOTH = Set.of("terracore.configuration.hud", "terracore.metal.heat", "terracore.forecast.hours",
            "terracore.forecast.days", "terracore.barometer.reading", "commands.terracore.disaster.list.entry", "terracore.duration.seconds",
            "terracore.duration.minutes", "terracore.duration.days", "key.category.terracore.main",
            "terracore.configuration.atlas", "terracore.map.north", "terracore.map.south", "terracore.map.axis.x", "terracore.map.axis.y",
            "terracore.map.axis.z", "terracore.map.coordinates", "terracore.map.coordinates.flat", "terracore.waypoint.meters",
            "terracore.waypoint.kilometers");

    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d+\\$)?[sd%]");
    private static final Pattern WORD = Pattern.compile("\\p{L}+");
    private static final Pattern ENGLISH_WORD = Pattern.compile("(?i)\\b(the|and|with|of|is|are|your|you|this|when|while|whether|enables|scales|default|season|shelter)\\b");
    /** Palavras frequentes que só existem com acento, e as terminações -ção e -ções. */
    private static final Pattern MISSING_ACCENT = Pattern.compile(
            "(?iU)\\b(nao|voce|agua|verao|tambem|maximo|maxima|minimo|proximo|proxima|nivel|area|umido|estacao|\\w+cao|\\w+coes)\\b");

    private static final Pattern LITERAL = Pattern.compile("Component\\s*\\.\\s*(?:literal|nullToEmpty)\\(\\s*(\"(?:[^\"\\\\]|\\\\.)*\"|[^\"])");
    private static final Pattern APPENDED_TEXT = Pattern.compile("\\.append\\((\"(?:[^\"\\\\]|\\\\.)*\")\\)");
    private static final Pattern KEY = Pattern.compile(
            "\"((?:terracore|(?:commands|block|item|effect|key|death\\.attack|advancements)\\.terracore)\\.[A-Za-z0-9_.]+)\"");

    private static Path file(String language) {
        String name = "/assets/terracore/lang/" + language + ".json";
        try {
            var resource = TerraCore.class.getResource(name);
            assertNotNull(resource, name);
            return Path.of(resource.toURI());
        } catch (URISyntaxException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** Lê com o leitor do Gson, que mostra as chaves repetidas em vez de ficar com a última. */
    private static Map<String, String> read(String language) throws IOException {
        Map<String, String> translations = new LinkedHashMap<>();
        try (JsonReader reader = new JsonReader(new StringReader(Files.readString(file(language))))) {
            reader.setStrictness(Strictness.STRICT);
            reader.beginObject();
            while (reader.hasNext()) {
                String key = reader.nextName();
                assertEquals(null, translations.put(key, reader.nextString()), "chave repetida em " + language + ": " + key);
            }
            reader.endObject();
        }
        return translations;
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, PORTUGUESE})
    void filesAreCleanUtf8(String language) throws IOException {
        byte[] bytes = Files.readAllBytes(file(language));
        // O decodificador falha em bytes inválidos, em vez de trocá-los.
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        assertFalse(text.startsWith("\uFEFF"), "com BOM");
        assertFalse(text.contains("\r"), "com CRLF");
        assertFalse(text.contains("\uFFFD") || text.contains("Ã"), "com caracteres corrompidos");
    }

    @Test
    void bothLanguagesHaveTheSameKeysAndPlaceholders() throws IOException {
        Map<String, String> english = read(ENGLISH);
        Map<String, String> portuguese = read(PORTUGUESE);
        assertEquals(english.keySet(), portuguese.keySet());
        english.forEach((key, text) -> {
            assertFalse(text.isBlank() || portuguese.get(key).isBlank(), key + " vazia");
            assertEquals(placeholders(text), placeholders(portuguese.get(key)), key);
        });
    }

    private static List<String> placeholders(String text) {
        return PLACEHOLDER.matcher(text).results().map(MatchResult::group).sorted().toList();
    }

    @Test
    void portugueseIsTranslatedAndAccented() throws IOException {
        Map<String, String> english = read(ENGLISH);
        List<String> problems = new ArrayList<>();
        read(PORTUGUESE).forEach((key, text) -> {
            boolean hasWords = WORD.matcher(PLACEHOLDER.matcher(text).replaceAll("")).find();
            if (hasWords && text.equals(english.get(key)) && !SAME_IN_BOTH.contains(key) || ENGLISH_WORD.matcher(text).find()) {
                problems.add("em inglês: " + key + " = " + text);
            }
            if (MISSING_ACCENT.matcher(text).find()) {
                problems.add("sem acento: " + key + " = " + text);
            }
        });
        assertEquals(List.of(), problems);
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, PORTUGUESE})
    void interfaceOptionsAreTranslated(String language) throws IOException {
        Map<String, String> translations = read(language);
        Stream.<TranslatableEnum[]>of(HudAnchor.values(), HudChatBehavior.values(), HydrationStyle.values(), MinimapShape.values(),
                WaypointIcon.values()).flatMap(Stream::of).forEach(value -> {
            String key = ((TranslatableContents) value.getTranslatedName().getContents()).getKey();
            assertTrue(translations.containsKey(key), key);
        });
    }

    private static Map<Path, String> sources() throws IOException {
        Path root = file(ENGLISH);
        while (root != null && !Files.isDirectory(root.resolve("src/main/java"))) {
            root = root.getParent();
        }
        assertNotNull(root, "código-fonte não encontrado");
        Map<Path, String> sources = new LinkedHashMap<>();
        try (Stream<Path> files = Files.walk(root.resolve("src/main/java"))) {
            for (Path path : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                sources.put(path.getFileName(), Files.readString(path));
            }
        }
        assertFalse(sources.isEmpty());
        return sources;
    }

    /** Só separadores e símbolos podem ser fixos. Um literal montado com uma variável também não passa. */
    @Test
    void codeHasNoHardcodedText() throws IOException {
        List<String> problems = new ArrayList<>();
        sources().forEach((path, source) -> {
            for (Pattern pattern : List.of(LITERAL, APPENDED_TEXT)) {
                pattern.matcher(source).results().map(match -> match.group(1))
                        .filter(argument -> !argument.startsWith("\"") || WORD.matcher(argument).find())
                        .forEach(argument -> problems.add(path + ": " + argument));
            }
        });
        assertEquals(List.of(), problems);
    }

    @Test
    void everyKeyInTheCodeExists() throws IOException {
        Set<String> keys = read(ENGLISH).keySet();
        List<String> missing = new ArrayList<>();
        // Uma chave que termina em ponto é completada em tempo de execução.
        sources().forEach((path, source) -> KEY.matcher(source).results().map(match -> match.group(1))
                .filter(key -> key.endsWith(".") ? keys.stream().noneMatch(known -> known.startsWith(key)) : !keys.contains(key))
                .forEach(key -> missing.add(path + ": " + key)));
        assertEquals(List.of(), missing);
    }

    @Test
    void oldModNameIsGone() throws IOException {
        // Montado em partes para este arquivo não ser um resto do nome antigo.
        Pattern oldName = Pattern.compile("terra" + "viva", Pattern.CASE_INSENSITIVE);
        sources().forEach((path, source) -> assertFalse(oldName.matcher(source).find(), path.toString()));
        for (String language : List.of(ENGLISH, PORTUGUESE)) {
            read(language).forEach((key, text) -> assertFalse(oldName.matcher(key + text).find(), key));
        }
    }
}
