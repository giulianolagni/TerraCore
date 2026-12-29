package com.terracore.core;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.terracore.TerraCore;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.client.resources.sounds.SoundEventRegistration;
import net.minecraft.client.resources.sounds.SoundEventRegistrationSerializer;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Cada som registrado tem definição, legenda e um .ogg que o decodificador do jogo lê e que se repete sem estalo. */
@ExtendWith(EphemeralTestServerProvider.class)
class SoundIntegrityTest {
    private static final Gson GSON = new GsonBuilder().registerTypeAdapter(SoundEventRegistration.class, new SoundEventRegistrationSerializer()).create();
    private static final String SOUNDS = "assets/terracore/sounds";

    private static AssetPack pack;
    private static Map<String, SoundEventRegistration> definitions;

    @BeforeAll
    static void open() throws Exception {
        pack = new AssetPack();
        JsonObject json = pack.json(SOUNDS + ".json");
        definitions = json.keySet().stream().collect(Collectors.toMap(name -> name, name -> GSON.fromJson(json.get(name), SoundEventRegistration.class)));
    }

    @AfterAll
    static void close() throws Exception {
        pack.close();
    }

    @Test
    void everySoundIsRegisteredAndDefined() {
        Set<String> registered = BuiltInRegistries.SOUND_EVENT.keySet().stream().filter(id -> id.getNamespace().equals(TerraCore.MOD_ID))
                .map(id -> id.getPath()).collect(Collectors.toSet());
        assertFalse(registered.isEmpty());
        assertEquals(registered, definitions.keySet());
    }

    @Test
    void subtitlesAreTranslated() {
        assertAll(definitions.entrySet().stream().map(entry -> () -> {
            String subtitle = ((TranslatableContents) entry.getValue().getSubtitle().getContents()).getKey();
            assertEquals("subtitles.terracore." + entry.getKey(), subtitle);
            String english = AssetPack.language("en_us").get(subtitle).getAsString();
            String portuguese = AssetPack.language("pt_br").get(subtitle).getAsString();
            assertFalse(english.isBlank() || portuguese.isBlank(), subtitle);
            assertNotEquals(english, portuguese, subtitle);
        }));
    }

    @Test
    void everyFileIsUsed() {
        Set<String> used = new TreeSet<>();
        definitions.values().forEach(definition -> definition.getSounds().forEach(sound -> used.add(sound.getLocation().getPath() + ".ogg")));
        assertEquals(used, new TreeSet<>(AssetPack.list(SOUNDS, ".ogg")));
    }

    /** Estéreo, porque os sons cercam o jogador; de 5 a 20 segundos, para não cansar nem pesar na memória. */
    @Test
    void filesDecodeAndLoopSeamlessly() {
        assertAll(AssetPack.list(SOUNDS, ".ogg").stream().map(file -> () -> {
            try (JOrbisAudioStream stream = new JOrbisAudioStream(open(file))) {
                assertEquals(2, stream.getFormat().getChannels(), file);
                float rate = stream.getFormat().getSampleRate();
                assertEquals(44100, rate, file);
                FloatArrayList samples = new FloatArrayList();
                while (stream.readChunk(samples::add)) {
                    // Só acumula.
                }
                double seconds = samples.size() / 2 / rate;
                assertTrue(seconds >= 5 && seconds <= 20, file + " dura " + seconds + " s");
                double peak = 0;
                double largestStep = 0;
                for (int i = 0; i < samples.size(); i++) {
                    peak = Math.max(peak, Math.abs(samples.getFloat(i)));
                    if (i >= 2) {
                        largestStep = Math.max(largestStep, Math.abs(samples.getFloat(i) - samples.getFloat(i - 2)));
                    }
                }
                assertTrue(peak > 0.1 && peak < 1, file + " tem pico " + peak);
                for (int channel = 0; channel < 2; channel++) {
                    double seam = Math.abs(samples.getFloat(channel) - samples.getFloat(samples.size() - 2 + channel));
                    assertTrue(seam <= largestStep, file + " estala ao repetir: " + seam);
                }
            }
        }));
    }

    private static InputStream open(String file) throws IOException {
        InputStream stream = TerraCore.class.getResourceAsStream("/" + SOUNDS + "/" + file);
        assertNotNull(stream, file);
        return stream;
    }
}
