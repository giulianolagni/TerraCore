package com.terracore.almanac;

import com.terracore.TerraCore;
import com.terracore.atlas.AtlasModule;
import com.terracore.config.ServerConfig;
import com.terracore.config.section.ConfigSection;
import com.terracore.core.CryogenicCore;
import com.terracore.disaster.DisasterContent;
import com.terracore.ecology.FloraContent;
import com.terracore.engineering.EngineeringContent;
import com.terracore.expedition.ExpeditionContent;
import com.terracore.food.FoodContent;
import com.terracore.food.KitchenContent;
import com.terracore.forge.ForgeContent;
import com.terracore.health.HealthContent;
import com.terracore.instrument.InstrumentContent;
import com.terracore.livestock.LivestockContent;
import com.terracore.shelter.ShelterContent;
import com.terracore.thermal.ClothingContent;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * As abas do almanaque e as seções de cada uma. Os textos ficam nos arquivos de idioma, em
 * {@code terracore.almanac.<aba>.<seção>}.
 */
public enum AlmanacTopic {
    SEASONS(hud("season_spring"), modules(config -> config.season),
            section("year", item(() -> Items.CLOCK)),
            section("spring", hud("season_spring")),
            section("summer", hud("season_summer")),
            section("autumn", hud("season_autumn")),
            section("winter", hud("season_winter")),
            section("crops", item(() -> Items.WHEAT)),
            section("wildlife", item(() -> Items.LEATHER))),
    LIVESTOCK(item(LivestockContent.HAY_TROUGH), modules(config -> config.livestock, config -> config.village),
            section("cold", hud("thermometer_freezing")),
            section("trough", item(LivestockContent.HAY_TROUGH)),
            section("refuge", item(() -> Items.BELL)),
            section("trades", item(() -> Items.EMERALD)),
            section("guardian", item(EngineeringContent.RADIATOR))),
    COOKING(item(KitchenContent.IRON_POT_ITEM), modules(config -> config.food),
            section("food", item(FoodContent.ICEBOX)),
            section("pot", item(KitchenContent.IRON_POT_ITEM)),
            section("hot_dishes", item(KitchenContent.HEARTY_STEW)),
            section("jams", item(KitchenContent.BERRY_JAM)),
            section("cold_drinks", item(KitchenContent.ICED_BERRY_JUICE)),
            section("fermentation", item(KitchenContent.FERMENTATION_BARREL_ITEM)),
            section("diet", hud("nutrition"))),
    SHELTER(hud("shelter_vented"), modules(config -> config.shelter, config -> config.thermal),
            section("body", hud("thermometer_cold")),
            section("room", hud("shelter_vented")),
            section("smoke", hud("shelter_sealed")),
            section("clothing", item(ClothingContent.FUR_SET.get(1))),
            section("wet", hud("wet")),
            section("greenhouse", hud("greenhouse"))),
    EXPEDITION(item(ExpeditionContent.CARGO_SLED_ITEM), modules(config -> config.expedition, config -> config.shelter),
            section("tent", item(ShelterContent.PORTABLE_TENT_ITEM)),
            section("sleeping_bag", item(ExpeditionContent.SLEEPING_BAG_ITEM)),
            section("sled", item(ExpeditionContent.CARGO_SLED_ITEM)),
            section("team", item(() -> Items.LEAD)),
            section("snow_gear", item(DisasterContent.SNOW_BOOTS))),
    DIMENSIONS(item(CryogenicCore.ITEM), modules(config -> config.climate),
            section("nether", item(() -> Items.NETHERRACK)),
            section("end", item(() -> Items.END_STONE)),
            section("ice_caves", item(() -> Items.ICICLE)),
            section("cryogenic_core", item(CryogenicCore.ITEM))),
    FORGE(item(ForgeContent.FORGE), modules(config -> config.forge),
            section("sharpening", item(ForgeContent.SHARPENING_WHEEL)),
            section("heating", item(ForgeContent.FORGE)),
            section("quenching", item(() -> Items.CAULDRON)),
            section("oil", item(ForgeContent.QUENCHING_OIL)),
            section("burns", item(() -> Items.LEATHER))),
    BOILERS(item(EngineeringContent.STEAM_BOILER), modules(config -> config.engineering),
            section("campfire", item(EngineeringContent.REINFORCED_CAMPFIRE)),
            section("oven", item(EngineeringContent.BRICK_OVEN)),
            section("boiler", item(EngineeringContent.STEAM_BOILER)),
            section("pipes", item(EngineeringContent.HEAT_PIPE)),
            section("radiator", item(EngineeringContent.RADIATOR)),
            section("water_wheel", item(EngineeringContent.WATER_WHEEL)),
            section("suit", item(ClothingContent.CLIMATE_CHESTPLATE))),
    DISASTERS(item(DisasterContent.WEATHER_STATION), modules(config -> config.disaster),
            section("forecast", item(DisasterContent.BAROMETER)),
            section("station", item(DisasterContent.WEATHER_STATION)),
            section("instruments", item(InstrumentContent.WEATHERVANE)),
            section("monsoon", hud("monsoon")),
            section("heat_wave", hud("heat_wave")),
            section("gale", hud("gale")),
            section("blizzard", hud("blizzard")),
            section("condenser", item(DisasterContent.LIGHTNING_CONDENSER))),
    MEDICINE(item(HealthContent.BANDAGE), modules(config -> config.health),
            section("thirst", hud("water_full")),
            section("water", item(HealthContent.CHARCOAL_FILTER)),
            section("fracture", hud("fracture")),
            section("bleeding", hud("bleeding")),
            section("common_cold", hud("common_cold")),
            section("herbs", item(FloraContent.MEDICINAL_HERB_ITEM))),
    RECIPES(sprite("almanac/icon_recipes"), modules(),
            section("guide", sprite("almanac/icon_recipes"), "toggle_guide", "show_recipes", "show_uses"),
            section("search", item(() -> Items.NAME_TAG)),
            section("bookmarks", item(() -> Items.WRITABLE_BOOK), "bookmark"),
            section("transfer", item(() -> Items.CRAFTING_TABLE)),
            section("lens", sprite("almanac/icon_lens"), "toggle_lens")),
    ATLAS(item(AtlasModule.CARTOGRAPHER_COMPASS), modules(config -> config.atlas),
            section("map", item(() -> Items.FILLED_MAP), "open_map"),
            section("minimap", sprite("map/player_arrow"), "toggle_minimap", "cycle_zoom"),
            section("waypoints", sprite("map/icon_star"), "new_waypoint", "toggle_markers"),
            section("automatic", sprite("map/icon_camp")),
            section("sharing", sprite("map/action_share")),
            section("compass", item(AtlasModule.CARTOGRAPHER_COMPASS))),
    DATAPACKS(sprite("almanac/icon_datapacks"), modules(),
            section("about", sprite("almanac/icon_datapacks")),
            section("food", item(() -> Items.BREAD)),
            section("crops", item(() -> Items.WHEAT_SEEDS)),
            section("clothing", item(() -> Items.LEATHER_CHESTPLATE)),
            section("blocks", item(() -> Items.CAMPFIRE)));

    private final Icon icon;
    private final List<Function<ServerConfig, ConfigSection>> modules;
    private final List<Section> sections;

    AlmanacTopic(Icon icon, List<Function<ServerConfig, ConfigSection>> modules, SectionDraft... sections) {
        this.icon = icon;
        this.modules = modules;
        this.sections = Stream.of(sections).map(draft -> new Section(this.key() + "." + draft.name, draft.icon, draft.keys)).toList();
    }

    public Icon icon() {
        return this.icon;
    }

    public List<Section> sections() {
        return this.sections;
    }

    public Component title() {
        return Component.translatable(this.key());
    }

    /** Se algum dos módulos do assunto está ligado neste mundo. Um assunto sem módulo vale sempre. */
    public boolean isEnabled() {
        return this.modules.isEmpty() || this.modules.stream().anyMatch(module -> module.apply(ServerConfig.INSTANCE).isEnabled());
    }

    private String key() {
        return "terracore.almanac." + this.name().toLowerCase(Locale.ROOT);
    }

    @SafeVarargs
    private static List<Function<ServerConfig, ConfigSection>> modules(Function<ServerConfig, ConfigSection>... modules) {
        return List.of(modules);
    }

    private static SectionDraft section(String name, Icon icon, String... keys) {
        return new SectionDraft(name, icon, List.of(keys));
    }

    private static Icon item(Supplier<? extends ItemLike> item) {
        return new ItemIcon(item);
    }

    private static Icon sprite(String path) {
        return new SpriteIcon(TerraCore.id(path));
    }

    private static Icon hud(String name) {
        return sprite("hud/" + name);
    }

    private record SectionDraft(String name, Icon icon, List<String> keys) {
    }

    /**
     * Um trecho da página: ícone, título e texto.
     *
     * @param keys teclas do mod citadas no texto, na ordem dos parâmetros dele. Aparecem como o jogador as configurou.
     */
    public record Section(String key, Icon icon, List<String> keys) {
        public Component title() {
            return Component.translatable(this.key);
        }

        public Component text() {
            return Component.translatable(this.key + ".text", this.keys.stream().map(name -> Component.keybind("key.terracore." + name)).toArray());
        }
    }

    /** O desenho que acompanha uma aba ou seção. */
    public sealed interface Icon {
    }

    /** Um item. Os indicadores do HUD usam {@link SpriteIcon}, para o jogador reconhecê-los. */
    public record ItemIcon(Supplier<? extends ItemLike> item) implements Icon {
        public ItemStack stack() {
            return new ItemStack(this.item.get());
        }
    }

    public record SpriteIcon(Identifier sprite) implements Icon {
    }
}
