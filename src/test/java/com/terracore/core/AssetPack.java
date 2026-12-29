package com.terracore.core;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.terracore.TerraCore;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.client.resources.model.cuboid.ItemModelGenerator;
import net.minecraft.client.resources.model.cuboid.UnbakedCuboidGeometry;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * Lê os recursos do mod, do classpath, e os do jogo, do jar em que o NeoForge os empacota: os assets do Minecraft não
 * fazem parte do classpath dos testes.
 */
final class AssetPack implements AutoCloseable {
    private static final String KNOWN_FILE = "assets/terracore/lang/en_us.json";

    private final ZipFile game;

    AssetPack() throws IOException, URISyntaxException {
        this.game = new ZipFile(Path.of(Block.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toFile());
    }

    @Override
    public void close() throws IOException {
        this.game.close();
    }

    /** A pasta do projeto, para os testes que leem o código e a documentação. */
    static Path projectRoot() {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.isDirectory(root.resolve("src/main/java"))) {
            root = root.getParent();
        }
        assertNotNull(root, "código-fonte não encontrado");
        return root;
    }

    /** O modelo e os pais dele que são do mod. */
    Set<Identifier> familyOf(Identifier model) {
        Set<Identifier> family = new HashSet<>();
        @Nullable Identifier next = model;
        while (next != null && next.getNamespace().equals(TerraCore.MOD_ID) && family.add(next)) {
            JsonElement parent = this.json("assets/terracore/models/" + next.getPath() + ".json").get("parent");
            next = parent == null ? null : Identifier.parse(parent.getAsString());
        }
        return family;
    }

    /** A pasta dos recursos compilados do mod. */
    private static Path resources() {
        try {
            // O classpath só acha arquivos, não pastas: a raiz sai de um arquivo conhecido.
            var known = TerraCore.class.getResource("/" + KNOWN_FILE);
            assertNotNull(known, KNOWN_FILE);
            Path root = Path.of(known.toURI());
            for (int depth = Path.of(KNOWN_FILE).getNameCount(); depth > 0; depth--) {
                root = root.getParent();
            }
            return root;
        } catch (URISyntaxException e) {
            throw new IllegalStateException(KNOWN_FILE, e);
        }
    }

    static boolean hasFolder(String folder) {
        return Files.isDirectory(resources().resolve(folder));
    }

    /** Arquivos do mod dentro de uma pasta, como caminhos relativos a ela, com a extensão informada. */
    static List<String> list(String folder, String extension) {
        Path base = resources().resolve(folder);
        try (Stream<Path> files = Files.walk(base)) {
            return files.filter(Files::isRegularFile).map(file -> base.relativize(file).toString().replace('\\', '/'))
                    .filter(file -> file.endsWith(extension)).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(folder, e);
        }
    }

    boolean exists(String path) {
        return TerraCore.class.getResource("/" + path) != null || this.game.getEntry(path) != null;
    }

    private String text(String path) {
        try (InputStream mod = TerraCore.class.getResourceAsStream("/" + path)) {
            if (mod != null) {
                return new String(mod.readAllBytes(), StandardCharsets.UTF_8);
            }
            var entry = this.game.getEntry(path);
            assertNotNull(entry, "não existe: " + path);
            try (InputStream vanilla = this.game.getInputStream(entry)) {
                return new String(vanilla.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }

    JsonObject json(String path) {
        return JsonParser.parseString(this.text(path)).getAsJsonObject();
    }

    /** Lê o arquivo com o codec do próprio jogo. */
    <T> T parse(String path, Codec<T> codec) {
        return parse(path, this.json(path), codec);
    }

    static <T> T parse(String source, JsonElement json, Codec<T> codec) {
        return codec.parse(JsonOps.INSTANCE, json).getOrThrow(message -> new AssertionError(source + ": " + message));
    }

    static BufferedImage image(String path) {
        try (InputStream stream = TerraCore.class.getResourceAsStream("/" + path)) {
            assertNotNull(stream, "não existe: " + path);
            BufferedImage image = ImageIO.read(stream);
            assertNotNull(image, "não é um PNG: " + path);
            return image;
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }

    static JsonObject language(String language) {
        try (Reader reader = new InputStreamReader(TerraCore.class.getResourceAsStream("/assets/terracore/lang/" + language + ".json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(language, e);
        }
    }

    /**
     * Carrega um modelo com o leitor do jogo, resolve as texturas pela cadeia de pais e confere se cada face, camada e
     * partícula aponta para um arquivo que existe. Devolve as texturas usadas.
     */
    List<Identifier> texturesOf(Identifier model, boolean isBlock) {
        TextureSlots.Resolver resolver = new TextureSlots.Resolver();
        @Nullable UnbakedCuboidGeometry geometry = null;
        boolean generated = false;
        @Nullable Identifier next = model;
        while (next != null) {
            if (next.equals(ItemModelGenerator.GENERATED_ITEM_MODEL_ID)) {
                generated = true;
                break;
            }
            CuboidModel loaded = CuboidModel.fromStream(new StringReader(this.text("assets/" + next.getNamespace() + "/models/" + next.getPath() + ".json")));
            resolver.addLast(loaded.textureSlots());
            if (geometry == null) {
                geometry = (UnbakedCuboidGeometry) loaded.geometry();
            }
            next = loaded.parent();
        }
        if (!generated && geometry == null) {
            throw new AssertionError(model + " não tem forma");
        }
        TextureSlots slots = resolver.resolve(model::toString);
        Stream<String> faces = generated ? Stream.of("layer0")
                : geometry.elements().stream().flatMap(element -> element.faces().values().stream()).map(face -> face.texture());
        return Stream.concat(faces, isBlock ? Stream.of("particle") : Stream.empty()).distinct().map(slot -> {
            @Nullable Material material = slots.getMaterial(slot);
            assertNotNull(material, model + " não define a textura " + slot);
            Identifier texture = material.sprite();
            String path = "assets/" + texture.getNamespace() + "/textures/" + texture.getPath() + ".png";
            if (!this.exists(path)) {
                throw new AssertionError(model + " usa uma textura que não existe: " + path);
            }
            return texture;
        }).distinct().toList();
    }
}
