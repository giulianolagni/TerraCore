package com.terracore.core;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.terracore.TerraCore;
import com.terracore.almanac.AlmanacTopic;
import com.terracore.atlas.WaypointIcon;
import com.terracore.disaster.DisasterType;
import com.terracore.ecology.SeasonalPlantBlock;
import com.terracore.food.FoodContent;
import com.terracore.food.PreparationStatus;
import com.terracore.season.Season;
import com.terracore.shelter.ShelterContent;
import com.terracore.shelter.TentBlock;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.client.ClientBootstrap;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.VariantSelector;
import net.minecraft.client.renderer.block.dispatch.multipart.Condition;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.gui.GuiMetadataSection;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Tudo o que o mod registra tem aparência, dados e nome válidos. As listas saem dos registros, e os arquivos são lidos
 * com os leitores do próprio jogo: um bloco ou item novo sem algum dos arquivos falha aqui.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class AssetIntegrityTest {
    private static final List<String> LANGUAGES = List.of("en_us", "pt_br");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d+\\$)?s");
    private static final int SMALLEST_FLAT_SIDE = 16;

    private static AssetPack pack;

    @BeforeAll
    static void open() throws Exception {
        ClientBootstrap.bootstrap();
        pack = new AssetPack();
    }

    @AfterAll
    static void close() throws Exception {
        pack.close();
    }

    private static <T> List<T> ours(Registry<T> registry) {
        List<T> entries = registry.stream().filter(entry -> registry.getKey(entry).getNamespace().equals(TerraCore.MOD_ID)).toList();
        assertFalse(entries.isEmpty());
        return entries;
    }

    /** Confere cada item e relata todas as falhas de uma vez. */
    private static <T> void forEach(Iterable<T> values, Consumer<T> check) {
        List<org.junit.jupiter.api.function.Executable> checks = new ArrayList<>();
        values.forEach(value -> checks.add(() -> check.accept(value)));
        assertFalse(checks.isEmpty());
        assertAll(checks);
    }

    private static void assertTranslated(String key) {
        for (String language : LANGUAGES) {
            JsonElement text = AssetPack.language(language).get(key);
            assertNotNull(text, language + " sem tradução para " + key);
            assertFalse(text.getAsString().isBlank(), language + " com texto vazio em " + key);
        }
    }

    private static void assertTranslated(Component component) {
        assertTranslated(((TranslatableContents) component.getContents()).getKey());
    }

    private static List<Identifier> modelsOf(JsonElement variant) {
        Stream<JsonElement> variants = variant.isJsonArray() ? variant.getAsJsonArray().asList().stream() : Stream.of(variant);
        return variants.map(json -> AssetPack.parse("variante", json, Variant.CODEC).modelLocation()).toList();
    }

    /** O meio do piso da tenda fica livre: esse estado só existe como combinação das propriedades. */
    private static boolean isNeverPlaced(BlockState state) {
        return state.is(ShelterContent.PORTABLE_TENT) && state.getValue(TentBlock.LAYER) == 0 && state.getValue(TentBlock.DEPTH) == 1
                && state.getValue(TentBlock.SIDE) == 1;
    }

    /** Lê o blockstate com as peças do jogo, exige que cubra todos os estados e devolve os modelos citados. */
    private static Set<Identifier> blockModels(Block block) {
        String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
        JsonObject json = pack.json("assets/terracore/blockstates/" + name + ".json");
        Set<Identifier> models = new HashSet<>();
        var definition = block.getStateDefinition();
        List<Predicate<BlockState>> selectors = new ArrayList<>();
        boolean multipart = json.has("multipart");
        if (multipart) {
            for (JsonElement part : json.getAsJsonArray("multipart")) {
                JsonObject selector = part.getAsJsonObject();
                models.addAll(modelsOf(selector.get("apply")));
                Predicate<BlockState> condition = selector.has("when")
                        ? AssetPack.parse(name, selector.get("when"), Condition.CODEC).instantiate(definition) : state -> true;
                selectors.add(condition);
            }
        } else {
            json.getAsJsonObject("variants").entrySet().forEach(variant -> {
                models.addAll(modelsOf(variant.getValue()));
                selectors.add(VariantSelector.predicate(definition, variant.getKey())::test);
            });
        }
        for (BlockState state : definition.getPossibleStates()) {
            if (isNeverPlaced(state)) {
                continue;
            }
            long matches = selectors.stream().filter(selector -> selector.test(state)).count();
            assertTrue(multipart ? matches > 0 : matches == 1, state + " tem " + matches + " modelos");
        }
        for (Predicate<BlockState> selector : selectors) {
            assertTrue(definition.getPossibleStates().stream().anyMatch(selector), name + " tem um modelo que nenhum estado usa");
        }
        return models;
    }

    private static Set<Identifier> itemModels(Item item) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        Set<Identifier> models = new HashSet<>();
        pack.parse("assets/terracore/items/" + id.getPath() + ".json", ClientItem.CODEC).model().resolveDependencies(models::add);
        assertFalse(models.isEmpty(), id + " não aponta para um modelo");
        return models;
    }

    @Test
    void blocksHaveStatesModelsAndNames() {
        forEach(ours(BuiltInRegistries.BLOCK), block -> {
            assertTranslated(block.getDescriptionId());
            forEach(blockModels(block), model -> pack.texturesOf(model, true));
        });
    }

    @Test
    void itemsHaveModelsAndNames() {
        forEach(ours(BuiltInRegistries.ITEM), item -> {
            assertTranslated(item.getDescriptionId());
            forEach(itemModels(item), model -> pack.texturesOf(model, false));
        });
    }

    @Test
    void everyModelAndTextureIsUsed() {
        Set<Identifier> models = new HashSet<>();
        ours(BuiltInRegistries.BLOCK).forEach(block -> models.addAll(blockModels(block)));
        ours(BuiltInRegistries.ITEM).forEach(item -> models.addAll(itemModels(item)));
        Set<String> used = new TreeSet<>();
        models.forEach(model -> pack.texturesOf(model, false).forEach(texture -> used.add(texture.getPath() + ".png")));
        for (String folder : List.of("block", "item")) {
            forEach(AssetPack.list("assets/terracore/textures/" + folder, ".png"),
                    file -> assertTrue(used.contains(folder + "/" + file), "nenhum modelo usa " + folder + "/" + file));
        }
    }

    @Test
    void effectsHaveIconsAndNames() {
        forEach(ours(BuiltInRegistries.MOB_EFFECT), effect -> {
            assertTranslated(effect.getDescriptionId());
            assertSize("mob_effect/" + BuiltInRegistries.MOB_EFFECT.getKey(effect).getPath(), 18, 18);
        });
    }

    private static void assertSize(String texture, int width, int height) {
        BufferedImage image = AssetPack.image("assets/terracore/textures/" + texture + ".png");
        assertEquals(width + "x" + height, image.getWidth() + "x" + image.getHeight(), texture);
    }

    /** Os componentes dos itens só existem depois que um servidor carrega os datapacks. */
    @Test
    void wornItemsHaveEquipmentAssets(MinecraftServer server) {
        Set<Identifier> assets = new HashSet<>();
        for (Item item : ours(BuiltInRegistries.ITEM)) {
            var equippable = item.components().get(DataComponents.EQUIPPABLE);
            if (equippable != null) {
                assets.add(equippable.assetId().orElseThrow(() -> new AssertionError(item + " não aparece no corpo")).identifier());
            }
        }
        assertEquals(AssetPack.list("assets/terracore/equipment", ".json"), assets.stream().map(id -> id.getPath() + ".json").sorted().toList());
        forEach(assets, asset -> {
            var info = pack.parse("assets/terracore/equipment/" + asset.getPath() + ".json", EquipmentClientInfo.CODEC);
            assertTrue(info.layers().containsKey(EquipmentClientInfo.LayerType.HUMANOID), asset + " não aparece em adultos");
            assertTrue(info.layers().containsKey(EquipmentClientInfo.LayerType.HUMANOID_BABY), asset + " não aparece em filhotes");
            info.layers().forEach((type, layers) -> layers.forEach(layer -> {
                boolean baby = type == EquipmentClientInfo.LayerType.HUMANOID_BABY;
                String path = layer.getTextureLocation(type).getPath();
                assertSize(path.substring("textures/".length(), path.length() - ".png".length()), 64, baby ? 64 : 32);
            }));
        });
    }

    /** Nenhuma textura vazia, lisa, preta ou com o magenta de textura ausente, e todas no tamanho que o jogo espera. */
    @Test
    void texturesAreDrawn() {
        forEach(AssetPack.list("assets/terracore/textures", ".png"), file -> {
            BufferedImage image = AssetPack.image("assets/terracore/textures/" + file);
            Set<Integer> colors = new HashSet<>();
            int brightest = 0;
            for (int pixel : image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth())) {
                if (pixel >>> 24 == 0) {
                    continue;
                }
                int red = pixel >> 16 & 0xFF;
                int green = pixel >> 8 & 0xFF;
                int blue = pixel & 0xFF;
                assertFalse(red > 220 && green < 40 && blue > 220, file + " tem magenta de textura ausente");
                colors.add(pixel);
                brightest = Math.max(brightest, Math.max(red, Math.max(green, blue)));
            }
            boolean small = image.getWidth() < SMALLEST_FLAT_SIDE || file.startsWith("particle/");
            assertTrue(colors.size() >= (small ? 2 : 3), file + " é lisa: " + colors.size() + " cores");
            assertTrue(brightest > 64, file + " é quase preta");
            if (file.startsWith("block/") || file.startsWith("item/")) {
                assertEquals(16, image.getWidth(), file);
                boolean animated = pack.exists("assets/terracore/textures/" + file + ".mcmeta");
                assertTrue(animated ? image.getHeight() > 16 && image.getHeight() % 16 == 0 : image.getHeight() == 16, file + " tem altura " + image.getHeight());
            }
        });
    }

    @Test
    void textureMetadataIsValid() {
        forEach(AssetPack.list("assets/terracore/textures", ".mcmeta"), file -> {
            String path = "assets/terracore/textures/" + file;
            assertTrue(pack.exists(path.substring(0, path.length() - ".mcmeta".length())), file + " sem textura");
            JsonObject json = pack.json(path);
            if (file.startsWith("gui/")) {
                AssetPack.parse(file, json.get("gui"), GuiMetadataSection.CODEC);
            } else {
                AssetPack.parse(file, json.get("animation"), AnimationMetadataSection.CODEC);
            }
        });
    }

    /** O cliente busca estes sprites pelo nome, montado no código. */
    @Test
    void spritesUsedByCodeExist() {
        List<String> hud = new ArrayList<>(List.of("thermometer_freezing", "thermometer_cold", "thermometer_mild", "thermometer_warm", "thermometer_hot",
                "water_empty", "water_full", "nutrition", "greenhouse", "shelter_vented", "shelter_sealed", "wet", "smoke",
                "fracture", "bleeding", "common_cold"));
        Stream.of(Season.values()).forEach(season -> hud.add("season_" + season.name().toLowerCase(Locale.ROOT)));
        Stream.of(DisasterType.values()).forEach(type -> hud.add(type.getSerializedName()));
        forEach(hud, name -> assertSize("gui/sprites/hud/" + name, 16, 16));
        forEach(List.of("droplet_empty", "droplet_half", "droplet_full"), name -> assertSize("gui/sprites/hud/" + name, 9, 9));
        forEach(List.of("page", "tab", "tab_highlighted", "tab_selected"),
                name -> assertTrue(pack.exists("assets/terracore/textures/gui/sprites/almanac/" + name + ".png"), name));
        forEach(List.of("footprint_boot", "footprint_paw", "breath"),
                name -> assertTrue(pack.exists("assets/terracore/textures/particle/" + name + ".png"), name));
        forEach(List.of("frost_vignette", "heat_vignette"), name -> assertSize("misc/" + name, 256, 144));
        forEach(List.of("badge", "player_arrow", "wind_arrow", "weather_clear", "weather_night", "weather_cloudy", "weather_rain", "weather_snow",
                "weather_storm", "action_shown", "action_hidden", "action_edit", "action_share", "action_delete"),
                name -> assertSize("gui/sprites/map/" + name, 16, 16));
        forEach(List.of(WaypointIcon.values()), icon -> assertSize("gui/sprites/" + icon.sprite().getPath(), 16, 16));
        assertSize("entity/weathervane", 32, 16);
        assertSize("entity/cargo_sled", 112, 64);
        assertSize("gui/container/preparation", 176, 166);
    }

    @Test
    void entitiesAndPreparationsAreNamed() {
        forEach(ours(BuiltInRegistries.ENTITY_TYPE), type -> assertTranslated(type.getDescriptionId()));
        forEach(List.of(PreparationStatus.values()), status -> assertTranslated(status.translationKey()));
    }

    @Test
    void almanacIsWritten() {
        forEach(List.of(AlmanacTopic.values()), topic -> {
            assertTranslated(topic.title());
            assertIcon(topic.icon());
            forEach(topic.sections(), section -> {
                assertTranslated(section.title());
                assertTranslated(section.text());
                assertIcon(section.icon());
            });
        });
    }

    private static void assertIcon(AlmanacTopic.Icon icon) {
        switch (icon) {
            case AlmanacTopic.ItemIcon item -> assertNotNull(item.item().get().asItem());
            case AlmanacTopic.SpriteIcon sprite -> assertSize("gui/sprites/" + sprite.sprite().getPath(), 16, 16);
        }
    }

    /** Itens que não se fabricam: as plantas se colhem, e a comida estragada é o que sobra das outras. */
    private static boolean isFound(Item item) {
        return item == FoodContent.SPOILED_FOOD.get() || item instanceof BlockItem block && block.getBlock() instanceof SeasonalPlantBlock;
    }

    @Test
    void everyItemHasAWorkingRecipe(MinecraftServer server) {
        Set<String> results = new HashSet<>();
        forEach(AssetPack.list("data/terracore/recipe", ".json"), file -> {
            Identifier id = TerraCore.id(file.substring(0, file.length() - ".json".length()));
            assertTrue(server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent(), id + " não carregou");
            JsonElement result = pack.json("data/terracore/recipe/" + file).get("result");
            if (result != null) {
                results.add(result.isJsonObject() ? result.getAsJsonObject().get("id").getAsString() : result.getAsString());
            }
        });
        forEach(ours(BuiltInRegistries.ITEM), item -> {
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            assertEquals(!isFound(item), results.contains(id), id + (isFound(item) ? " não deveria ter receita" : " não tem receita"));
        });
    }

    @Test
    void everyBlockHasALootTable(MinecraftServer server) {
        forEach(ours(BuiltInRegistries.BLOCK), block -> {
            ResourceKey<LootTable> key = block.getLootTable().orElseThrow(() -> new AssertionError(block + " não solta nada"));
            assertTrue(server.reloadableRegistries().getLootTable(key) != LootTable.EMPTY, key.identifier() + " não carregou");
            JsonObject json = pack.json("data/" + key.identifier().getNamespace() + "/loot_table/" + key.identifier().getPath() + ".json");
            // A tenda solta o próprio item por código, uma vez só, seja qual for o pedaço quebrado.
            assertEquals(block != ShelterContent.PORTABLE_TENT.get(), json.has("pools"), key.identifier().toString());
        });
    }

    @Test
    void advancementsAreCompleteAndTranslated(MinecraftServer server) {
        forEach(AssetPack.list("data/terracore/advancement", ".json"), file -> {
            Identifier id = TerraCore.id(file.substring(0, file.length() - ".json".length()));
            var holder = server.getAdvancements().get(id);
            assertNotNull(holder, id + " não carregou");
            holder.value().display().ifPresent(display -> {
                assertTranslated(display.title());
                assertTranslated(display.description());
                display.background().ifPresent(background ->
                        assertTrue(pack.exists("assets/terracore/textures/" + background.id().getPath() + ".png"), background.toString()));
            });
            assertEquals(file.startsWith("survival/"), holder.value().display().isPresent(), file);
        });
    }

    @Test
    void equipmentHasTooltips() {
        forEach(List.of("almanac", "barometer", "weather_station", "lightning_condenser", "snow_boots", "skis",
                "reinforced_campfire", "brick_oven", "water_wheel", "steam_boiler", "heat_pipe", "radiator", "portable_tent", "thermal_barrel",
                "climate_chestplate", "climate_suit", "splint", "bandage", "herbal_tea", "berry_tea", "dried_herbs",
                "weathervane", "wall_calendar", "wall_thermometer", "hay_trough", "iron_pot", "fermentation_barrel", "preserve_jar",
                "sleeping_bag", "cargo_sled", "icebox", "cryogenic_core", "cartographer_compass"),
                item -> assertTranslated("terracore.tooltip." + item));
    }

    @Test
    void deathMessagesAreTranslated() {
        forEach(Hardship.DAMAGE_TYPES, type -> {
            String key = "death.attack." + pack.json("data/terracore/damage_type/" + type.identifier().getPath() + ".json").get("message_id").getAsString();
            assertTranslated(key);
            assertTranslated(key + ".player");
        });
    }

    /** Uma tradução com menos parâmetros esconderia um valor; com mais, mostraria o código cru. */
    @Test
    void translationsTakeTheSameParameters() {
        JsonObject english = AssetPack.language("en_us");
        JsonObject portuguese = AssetPack.language("pt_br");
        forEach(english.keySet(), key -> assertEquals(PLACEHOLDER.matcher(english.get(key).getAsString()).results().count(),
                PLACEHOLDER.matcher(portuguese.get(key).getAsString()).results().count(), key));
    }
}
