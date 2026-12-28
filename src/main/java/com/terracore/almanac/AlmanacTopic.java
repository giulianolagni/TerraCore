package com.terracore.almanac;

import com.terracore.TerraCore;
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
    SEASONS(sprite("season_spring"), config -> config.season,
            section("year", item(() -> Items.CLOCK)),
            section("spring", sprite("season_spring")),
            section("summer", sprite("season_summer")),
            section("autumn", sprite("season_autumn")),
            section("winter", sprite("season_winter")),
            section("crops", item(() -> Items.WHEAT)),
            section("food", item(FoodContent.ICEBOX)),
            section("pot", item(KitchenContent.IRON_POT_ITEM)),
            section("cold_drinks", item(KitchenContent.ICED_BERRY_JUICE)),
            section("preserves", item(KitchenContent.FERMENTATION_BARREL_ITEM)),
            section("wildlife", item(() -> Items.LEATHER)),
            section("livestock", item(LivestockContent.HAY_TROUGH)),
            section("village", item(() -> Items.EMERALD))),
    SHELTER(item(ShelterContent.PORTABLE_TENT_ITEM), config -> config.shelter,
            section("body", sprite("thermometer_cold")),
            section("room", sprite("shelter_vented")),
            section("smoke", sprite("shelter_sealed")),
            section("clothing", item(ClothingContent.FUR_SET.get(1))),
            section("wet", sprite("wet")),
            section("nether", item(() -> Items.NETHERRACK)),
            section("end", item(() -> Items.END_STONE)),
            section("tent", item(ShelterContent.PORTABLE_TENT_ITEM)),
            section("sleeping_bag", item(ExpeditionContent.SLEEPING_BAG_ITEM)),
            section("sled", item(ExpeditionContent.CARGO_SLED_ITEM)),
            section("greenhouse", sprite("greenhouse"))),
    FORGE(item(ForgeContent.FORGE), config -> config.forge,
            section("sharpening", item(ForgeContent.SHARPENING_WHEEL)),
            section("heating", item(ForgeContent.FORGE)),
            section("quenching", item(() -> Items.CAULDRON)),
            section("oil", item(ForgeContent.QUENCHING_OIL)),
            section("burns", item(() -> Items.LEATHER))),
    BOILERS(item(EngineeringContent.STEAM_BOILER), config -> config.engineering,
            section("campfire", item(EngineeringContent.REINFORCED_CAMPFIRE)),
            section("oven", item(EngineeringContent.BRICK_OVEN)),
            section("boiler", item(EngineeringContent.STEAM_BOILER)),
            section("pipes", item(EngineeringContent.HEAT_PIPE)),
            section("radiator", item(EngineeringContent.RADIATOR)),
            section("water_wheel", item(EngineeringContent.WATER_WHEEL)),
            section("suit", item(ClothingContent.CLIMATE_CHESTPLATE)),
            section("cryogenic_core", item(CryogenicCore.ITEM))),
    DISASTERS(item(DisasterContent.WEATHER_STATION), config -> config.disaster,
            section("forecast", item(DisasterContent.BAROMETER)),
            section("station", item(DisasterContent.WEATHER_STATION)),
            section("instruments", item(InstrumentContent.WEATHERVANE)),
            section("monsoon", sprite("monsoon")),
            section("heat_wave", sprite("heat_wave")),
            section("gale", sprite("gale")),
            section("blizzard", sprite("blizzard")),
            section("condenser", item(DisasterContent.LIGHTNING_CONDENSER)),
            section("snow_gear", item(DisasterContent.SNOW_BOOTS))),
    MEDICINE(item(HealthContent.BANDAGE), config -> config.health,
            section("thirst", sprite("water_full")),
            section("water", item(HealthContent.CHARCOAL_FILTER)),
            section("fracture", sprite("fracture")),
            section("bleeding", sprite("bleeding")),
            section("common_cold", sprite("common_cold")),
            section("herbs", item(FloraContent.MEDICINAL_HERB_ITEM)),
            section("diet", sprite("nutrition")));

    private final Icon icon;
    private final Function<ServerConfig, ConfigSection> module;
    private final List<Section> sections;

    AlmanacTopic(Icon icon, Function<ServerConfig, ConfigSection> module, SectionDraft... sections) {
        this.icon = icon;
        this.module = module;
        this.sections = List.of(sections).stream().map(draft -> new Section(this.key() + "." + draft.name, draft.icon)).toList();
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

    /** Se o sistema está ligado neste mundo. */
    public boolean isEnabled() {
        return this.module.apply(ServerConfig.INSTANCE).isEnabled();
    }

    private String key() {
        return "terracore.almanac." + this.name().toLowerCase(Locale.ROOT);
    }

    private static SectionDraft section(String name, Icon icon) {
        return new SectionDraft(name, icon);
    }

    private static Icon item(Supplier<? extends ItemLike> item) {
        return new ItemIcon(item);
    }

    private static Icon sprite(String name) {
        return new SpriteIcon(TerraCore.id("hud/" + name));
    }

    private record SectionDraft(String name, Icon icon) {
    }

    /** Um trecho da página: ícone, título e texto. */
    public record Section(String key, Icon icon) {
        public Component title() {
            return Component.translatable(this.key);
        }

        public Component text() {
            return Component.translatable(this.key + ".text");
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
