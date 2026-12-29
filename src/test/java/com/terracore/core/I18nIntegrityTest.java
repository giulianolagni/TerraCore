package com.terracore.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.terracore.TerraCore;
import com.terracore.almanac.AlmanacTopic;
import com.terracore.atlas.WaypointIcon;
import com.terracore.client.HudAnchor;
import com.terracore.client.HudChatBehavior;
import com.terracore.client.HydrationStyle;
import com.terracore.client.MinimapShape;
import com.terracore.config.ClientConfig;
import com.terracore.config.ServerConfig;
import java.io.IOException;
import java.io.StringReader;
import java.net.URISyntaxException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.ClientBootstrap;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * O mod inteiro em inglês e português: arquivos íntegros, com as mesmas chaves, todas usadas, e nenhum texto fixo no
 * código. O que se vê na tela sai de registros, specs e arquivos, e cada nome precisa existir nos dois idiomas.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class I18nIntegrityTest {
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

    /** Textos fixos passados ao jogo para traduzir, nossos ou dele. */
    private static final Pattern TRANSLATED = Pattern.compile("Component\\s*\\.\\s*translatable\\(\\s*\"([^\"]+)\"\\s*[,)]");
    private static final Pattern STRING = Pattern.compile("\"([A-Za-z0-9_.]+)\"");
    private static final Pattern CONSTANT = Pattern.compile("\\b[A-Z][A-Z0-9_]*\\b");
    /** Tantas palavras seguidas iguais ao inglês só aparecem em uma frase que não foi traduzida. */
    private static final int COPIED_WORDS = 4;
    /** O nome de uma regra de jogo, como max_snow_accumulation_height, conta como uma palavra só. */
    private static final Pattern WORD_OR_ID = Pattern.compile("[\\p{L}_]+");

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

    /** Trechos em inglês esquecidos no meio de um texto traduzido, que a comparação do texto inteiro não veria. */
    @Test
    void portugueseHasNoCopiedPhrases() throws IOException {
        Map<String, String> english = read(ENGLISH);
        List<String> problems = new ArrayList<>();
        read(PORTUGUESE).forEach((key, text) -> {
            Set<String> phrases = phrases(english.get(key));
            phrases.retainAll(phrases(text));
            if (!phrases.isEmpty()) {
                problems.add(key + ": " + phrases);
            }
        });
        assertEquals(List.of(), problems);
    }

    private static Set<String> phrases(String text) {
        List<String> words = WORD_OR_ID.matcher(PLACEHOLDER.matcher(text).replaceAll(" ").toLowerCase(Locale.ROOT)).results().map(MatchResult::group).toList();
        Set<String> phrases = new HashSet<>();
        for (int start = 0; start + COPIED_WORDS <= words.size(); start++) {
            phrases.add(String.join(" ", words.subList(start, start + COPIED_WORDS)));
        }
        return phrases;
    }

    private static String keyOf(Component component) {
        return ((TranslatableContents) component.getContents()).getKey();
    }

    private static <T> Stream<T> ours(Registry<T> registry) {
        return registry.stream().filter(entry -> registry.getKey(entry).getNamespace().equals(TerraCore.MOD_ID));
    }

    private static Set<String> contentKeys() {
        Set<String> keys = new TreeSet<>();
        ours(BuiltInRegistries.BLOCK).forEach(block -> keys.add(block.getDescriptionId()));
        ours(BuiltInRegistries.ITEM).forEach(item -> keys.add(item.getDescriptionId()));
        ours(BuiltInRegistries.ENTITY_TYPE).forEach(type -> keys.add(type.getDescriptionId()));
        ours(BuiltInRegistries.MOB_EFFECT).forEach(effect -> keys.add(effect.getDescriptionId()));
        return keys;
    }

    /** As telas de Mods e de config do NeoForge montam estas chaves a partir do mod, dos arquivos e das opções. */
    private static Set<String> screenKeys() {
        Set<String> keys = new TreeSet<>(Set.of("neoforge.screen.mods.info.description.terracore", "terracore.configuration.title"));
        for (String file : List.of("synced", "client")) {
            keys.add("terracore.configuration.section.terracore." + file + ".toml");
            keys.add("terracore.configuration.section.terracore." + file + ".toml.title");
        }
        for (ModConfigSpec spec : List.of(ServerConfig.SPEC, ClientConfig.SPEC)) {
            spec.getSpec().valueMap().forEach((section, options) -> {
                String key = "terracore.configuration." + section;
                keys.addAll(List.of(key, key + ".tooltip", key + ".button"));
                ((UnmodifiableConfig) options).valueMap().keySet().forEach(option -> keys.addAll(List.of(key + "." + option, key + "." + option + ".tooltip")));
            });
        }
        return keys;
    }

    /** As teclas de Opções, Controles. A classe não é pública, porque só o cliente a usa. */
    private static Set<String> keybindKeys() throws ReflectiveOperationException {
        ClientBootstrap.bootstrap();
        Set<String> keys = new TreeSet<>();
        for (var field : Class.forName("com.terracore.client.TerraCoreKeys").getDeclaredFields()) {
            if (field.getType() == KeyMapping.class) {
                field.setAccessible(true);
                KeyMapping mapping = (KeyMapping) field.get(null);
                keys.addAll(List.of(mapping.getName(), keyOf(mapping.getCategory().label())));
            }
        }
        assertFalse(keys.isEmpty());
        return keys;
    }

    private static Set<String> soundKeys() {
        Set<String> keys = new TreeSet<>();
        try (AssetPack pack = new AssetPack()) {
            JsonObject sounds = pack.json("assets/terracore/sounds.json");
            sounds.keySet().forEach(sound -> keys.add(sounds.getAsJsonObject(sound).get("subtitle").getAsString()));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
        return keys;
    }

    private static Set<String> advancementAndDeathKeys() throws Exception {
        Set<String> keys = new TreeSet<>();
        try (AssetPack pack = new AssetPack()) {
            for (String file : AssetPack.list("data/terracore/advancement", ".json")) {
                JsonElement display = pack.json("data/terracore/advancement/" + file).get("display");
                if (display != null) {
                    for (String part : List.of("title", "description")) {
                        JsonObject text = display.getAsJsonObject().getAsJsonObject(part);
                        assertEquals(Set.of("translate"), text.keySet(), file + " tem texto fixo");
                        keys.add(text.get("translate").getAsString());
                    }
                }
            }
            for (String file : AssetPack.list("data/terracore/damage_type", ".json")) {
                String key = "death.attack." + pack.json("data/terracore/damage_type/" + file).get("message_id").getAsString();
                keys.addAll(List.of(key, key + ".player"));
            }
        }
        return keys;
    }

    private static Set<String> almanacKeys() {
        Set<String> keys = new TreeSet<>();
        for (AlmanacTopic topic : AlmanacTopic.values()) {
            keys.add(keyOf(topic.title()));
            topic.sections().forEach(section -> keys.addAll(List.of(keyOf(section.title()), keyOf(section.text()))));
        }
        return keys;
    }

    /** Tudo o que tem nome fora do código: registros, telas, teclas, sons, avanços, mortes e almanaque. */
    private static Set<String> derivedKeys() throws Exception {
        Set<String> keys = new TreeSet<>();
        for (Set<String> group : List.of(contentKeys(), screenKeys(), keybindKeys(), soundKeys(), advancementAndDeathKeys(), almanacKeys())) {
            assertFalse(group.isEmpty());
            keys.addAll(group);
        }
        return keys;
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, PORTUGUESE})
    void everythingOnScreenIsTranslated(String language) throws Exception {
        Set<String> missing = derivedKeys();
        missing.removeAll(read(language).keySet());
        assertEquals(Set.of(), missing);
    }

    /** Cada tecla citada no almanaque existe, e o texto tem um lugar para cada uma. */
    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, PORTUGUESE})
    void almanacNamesTheRightKeys(String language) throws Exception {
        Map<String, String> translations = read(language);
        Set<String> keybinds = keybindKeys();
        for (AlmanacTopic topic : AlmanacTopic.values()) {
            for (AlmanacTopic.Section section : topic.sections()) {
                section.keys().forEach(key -> assertTrue(keybinds.contains("key.terracore." + key), section.key() + " cita a tecla " + key));
                assertEquals(section.keys().size(), placeholders(translations.get(keyOf(section.text()))).size(), section.key());
            }
        }
    }

    /**
     * Uma chave é usada se vem do conteúdo, se está escrita no código ou se o código a completa: começa com um texto que
     * termina em ponto, e o resto é o nome de um item, de uma constante ou outro texto do código.
     */
    @Test
    void noKeyIsOrphaned() throws Exception {
        String code = String.join("\n", sources().values());
        Set<String> strings = STRING.matcher(code).results().map(match -> match.group(1)).collect(Collectors.toSet());
        Set<String> names = new HashSet<>(strings);
        CONSTANT.matcher(code).results().forEach(match -> names.add(match.group().toLowerCase(Locale.ROOT)));
        ours(BuiltInRegistries.ITEM).forEach(item -> names.add(BuiltInRegistries.ITEM.getKey(item).getPath()));
        // "terracore." sozinho serve a identificadores, e deixaria passar qualquer chave.
        List<String> prefixes = strings.stream().filter(text -> text.endsWith(".") && text.contains("terracore.") && !text.equals("terracore.")).toList();
        Set<String> orphans = new TreeSet<>(read(ENGLISH).keySet());
        orphans.removeAll(derivedKeys());
        orphans.removeAll(strings);
        orphans.removeIf(key -> prefixes.stream().anyMatch(prefix -> key.startsWith(prefix) && names.contains(key.substring(prefix.length()))));
        assertEquals(Set.of(), orphans);
    }

    /** Pega também as chaves do próprio jogo que mudaram de nome ou foram escritas errado. */
    @Test
    void everyTranslatableTextExists() throws Exception {
        Set<String> known = new HashSet<>(read(ENGLISH).keySet());
        try (AssetPack pack = new AssetPack()) {
            known.addAll(pack.json("assets/minecraft/lang/en_us.json").keySet());
        }
        List<String> missing = new ArrayList<>();
        sources().forEach((path, source) -> TRANSLATED.matcher(source).results().map(match -> match.group(1)).filter(key -> !known.contains(key))
                .forEach(key -> missing.add(path + ": " + key)));
        assertEquals(List.of(), missing);
    }

    private static Map<Path, String> sources() throws IOException {
        Path root = AssetPack.projectRoot();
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
