package com.terraviva.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.terraviva.TerraViva;
import com.terraviva.disaster.DisasterContent;
import com.terraviva.ecology.FloraContent;
import com.terraviva.ecology.SeasonalPlantBlock;
import com.terraviva.forge.ForgeContent;
import com.terraviva.thermal.ClothingContent;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Tudo o que o mod registra tem modelo, textura, loot e tradução, e os blocos têm receita, salvo os que só existem no mundo. */
class ContentCompletenessTest {
    private static final List<String> LANGUAGES = List.of("en_us", "pt_br");

    private static <T> List<T> ours(Registry<T> registry) {
        List<T> entries = registry.stream().filter(entry -> registry.getKey(entry).getNamespace().equals(TerraViva.MOD_ID)).toList();
        assertFalse(entries.isEmpty());
        return entries;
    }

    private static @Nullable JsonObject read(String path) throws IOException {
        try (var stream = TerraViva.class.getResourceAsStream(path)) {
            return stream == null ? null : JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void requireFile(List<String> missing, String path) {
        if (TerraViva.class.getResource(path) == null) {
            missing.add(path);
        }
    }

    private static void requireTranslation(List<String> missing, String key) throws IOException {
        for (String language : LANGUAGES) {
            JsonObject translations = read("/assets/terraviva/lang/" + language + ".json");
            assertNotNull(translations);
            if (!translations.has(key)) {
                missing.add(language + ": " + key);
            }
        }
    }

    @Test
    void blocksAreComplete() throws IOException {
        List<String> missing = new ArrayList<>();
        for (var block : ours(BuiltInRegistries.BLOCK)) {
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            requireTranslation(missing, block.getDescriptionId());
            requireFile(missing, "/assets/terraviva/blockstates/" + name + ".json");
            requireFile(missing, "/data/terraviva/loot_table/blocks/" + name + ".json");
            if (block != ForgeContent.OIL_CAULDRON.get() && !(block instanceof SeasonalPlantBlock)) {
                requireFile(missing, "/data/terraviva/recipe/" + name + ".json");
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void itemsAreComplete() throws IOException {
        List<String> missing = new ArrayList<>();
        for (var item : ours(BuiltInRegistries.ITEM)) {
            requireTranslation(missing, item.getDescriptionId());
            requireFile(missing, "/assets/terraviva/items/" + BuiltInRegistries.ITEM.getKey(item).getPath() + ".json");
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void effectsHaveNamesAndIcons() throws IOException {
        List<String> missing = new ArrayList<>();
        for (var effect : ours(BuiltInRegistries.MOB_EFFECT)) {
            requireTranslation(missing, effect.getDescriptionId());
            requireFile(missing, "/assets/terraviva/textures/mob_effect/" + BuiltInRegistries.MOB_EFFECT.getKey(effect).getPath() + ".png");
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void everyModelTextureExists() throws IOException {
        List<String> missing = new ArrayList<>();
        List<String> models = List.of("block/salting_barrel", "block/improved_smoker", "block/improved_smoker_on", "block/icebox", "block/icebox_cold",
                "block/forge", "block/forge_on", "block/sharpening_wheel", "block/oil_cauldron_level1", "block/oil_cauldron_level2", "block/oil_cauldron_full",
                "block/reinforced_campfire_ring", "block/brick_oven", "block/brick_oven_warm", "block/brick_oven_on",
                "block/water_wheel", "block/water_wheel_turning", "block/water_wheel_frozen", "block/steam_boiler", "block/steam_boiler_on",
                "block/heat_pipe_core", "block/heat_pipe_arm", "block/heat_pipe_inventory", "block/radiator", "block/radiator_on", "block/thermal_barrel",
                "block/portable_tent_wall", "block/portable_tent_door", "block/portable_tent_door_open", "block/portable_tent_roof",
                "block/weather_station", "block/weather_station_on", "block/lightning_condenser", "block/lightning_condenser_charged",
                "item/barometer", "item/snow_boots", "item/skis", "item/salt", "item/spoiled_food", "item/leather_canteen", "item/charcoal_filter", "item/compost", "item/quenching_oil",
                "item/reinforced_campfire", "item/portable_tent", "item/fur_pelt", "item/linen_cloth", "item/fur_hat", "item/fur_coat", "item/fur_pants", "item/fur_boots",
                "item/linen_hood", "item/linen_tunic", "item/linen_pants", "item/linen_shoes",
                "item/climate_helmet", "item/climate_chestplate", "item/climate_leggings", "item/climate_boots",
                "item/medicinal_herb", "item/wild_raspberry", "item/golden_chanterelle", "item/dried_herbs", "item/forest_stew",
                "item/splint", "item/bandage", "item/herbal_tea", "item/berry_tea");
        List<String> stages = FloraContent.plants().stream().map(plant -> "block/" + plant.getId().getPath() + "_stage")
                .flatMap(plant -> SeasonalPlantBlock.AGE.getPossibleValues().stream().map(age -> plant + age)).toList();
        for (String model : Stream.concat(models.stream(), stages.stream()).toList()) {
            JsonObject json = read("/assets/terraviva/models/" + model + ".json");
            assertNotNull(json, model);
            for (Map.Entry<String, JsonElement> texture : json.getAsJsonObject("textures").entrySet()) {
                Identifier id = Identifier.parse(texture.getValue().getAsString());
                // As texturas do jogo não fazem parte do classpath dos testes.
                if (id.getNamespace().equals(TerraViva.MOD_ID)) {
                    requireFile(missing, "/assets/terraviva/textures/" + id.getPath() + ".png");
                }
            }
        }
        for (String droplet : List.of("empty", "half", "full")) {
            requireFile(missing, "/assets/terraviva/textures/gui/sprites/hud/droplet_" + droplet + ".png");
        }
        // O cliente busca as pegadas pelo nome, direto no atlas de partículas.
        for (String footprint : List.of("boot", "paw")) {
            requireFile(missing, "/assets/terraviva/textures/particle/footprint_" + footprint + ".png");
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void wornItemsHaveTextures() throws IOException {
        List<String> missing = new ArrayList<>();
        for (var asset : List.of(DisasterContent.SNOW_BOOTS_ASSET, DisasterContent.SKIS_ASSET)) {
            String name = asset.identifier().getPath();
            assertNotNull(read("/assets/terraviva/equipment/" + name + ".json"), name);
            requireFile(missing, "/assets/terraviva/textures/entity/equipment/humanoid/" + name + ".png");
        }
        for (var asset : List.of(ClothingContent.FUR_ASSET, ClothingContent.LINEN_ASSET, ClothingContent.CLIMATE_ASSET)) {
            String name = asset.identifier().getPath();
            assertNotNull(read("/assets/terraviva/equipment/" + name + ".json"), name);
            requireFile(missing, "/assets/terraviva/textures/entity/equipment/humanoid/" + name + ".png");
            requireFile(missing, "/assets/terraviva/textures/entity/equipment/humanoid_leggings/" + name + ".png");
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void equipmentHasTooltips() throws IOException {
        List<String> missing = new ArrayList<>();
        for (String item : List.of("barometer", "weather_station", "lightning_condenser", "snow_boots", "skis",
                "reinforced_campfire", "brick_oven", "water_wheel", "steam_boiler", "heat_pipe", "radiator", "portable_tent", "thermal_barrel",
                "climate_chestplate", "climate_suit", "splint", "bandage", "herbal_tea", "berry_tea", "dried_herbs")) {
            requireTranslation(missing, "terraviva.tooltip." + item);
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void deathMessagesAreTranslated() throws IOException {
        List<String> missing = new ArrayList<>();
        for (var type : Hardship.DAMAGE_TYPES) {
            JsonObject json = read("/data/terraviva/damage_type/" + type.identifier().getPath() + ".json");
            assertNotNull(json, type.toString());
            String key = "death.attack." + json.get("message_id").getAsString();
            requireTranslation(missing, key);
            requireTranslation(missing, key + ".player");
        }
        assertEquals(List.of(), missing);
    }
}
