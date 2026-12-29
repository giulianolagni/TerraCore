package com.terracore.config;

import com.terracore.config.section.AgricultureConfig;
import com.terracore.config.section.AtlasConfig;
import com.terracore.config.section.ClimateConfig;
import com.terracore.config.section.ConfigSection;
import com.terracore.config.section.DisasterConfig;
import com.terracore.config.section.EcologyConfig;
import com.terracore.config.section.EngineeringConfig;
import com.terracore.config.section.ExpeditionConfig;
import com.terracore.config.section.FoodConfig;
import com.terracore.config.section.ForgeConfig;
import com.terracore.config.section.GeneralConfig;
import com.terracore.config.section.HealthConfig;
import com.terracore.config.section.LivestockConfig;
import com.terracore.config.section.SeasonConfig;
import com.terracore.config.section.ShelterConfig;
import com.terracore.config.section.ThermalConfig;
import com.terracore.config.section.VillageConfig;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Regras de jogo definidas pelo servidor e sincronizadas com os clientes.
 *
 * <p>Registrada como {@code ModConfig.Type.SYNCED}, o tipo que substituiu {@code SERVER} na 26.4.1. Os valores só
 * existem depois que o servidor começa a iniciar: não leia no construtor do mod, em registros nem no common setup.
 */
public final class ServerConfig {
    public static final ServerConfig INSTANCE;
    public static final ModConfigSpec SPEC;

    static {
        var pair = new ModConfigSpec.Builder().configure(ServerConfig::new);
        INSTANCE = pair.getLeft();
        SPEC = pair.getRight();
    }

    public final GeneralConfig server;
    public final SeasonConfig season;
    public final ClimateConfig climate;
    public final ShelterConfig shelter;
    public final FoodConfig food;
    public final AgricultureConfig agriculture;
    public final ForgeConfig forge;
    public final DisasterConfig disaster;
    public final ThermalConfig thermal;
    public final EngineeringConfig engineering;
    public final EcologyConfig ecology;
    public final HealthConfig health;
    public final LivestockConfig livestock;
    public final VillageConfig village;
    public final ExpeditionConfig expedition;
    public final AtlasConfig atlas;

    private final List<ConfigSection> sections;

    private ServerConfig(ModConfigSpec.Builder builder) {
        this.server = new GeneralConfig(builder);
        this.season = new SeasonConfig(builder);
        this.climate = new ClimateConfig(builder);
        this.shelter = new ShelterConfig(builder);
        this.food = new FoodConfig(builder);
        this.agriculture = new AgricultureConfig(builder);
        this.forge = new ForgeConfig(builder);
        this.disaster = new DisasterConfig(builder);
        this.thermal = new ThermalConfig(builder);
        this.engineering = new EngineeringConfig(builder);
        this.ecology = new EcologyConfig(builder);
        this.health = new HealthConfig(builder);
        this.livestock = new LivestockConfig(builder);
        this.village = new VillageConfig(builder);
        this.expedition = new ExpeditionConfig(builder);
        this.atlas = new AtlasConfig(builder);
        this.sections = List.of(this.season, this.climate, this.shelter, this.food, this.agriculture,
                this.forge, this.disaster, this.thermal, this.engineering, this.ecology, this.health, this.livestock, this.village,
                this.expedition, this.atlas);
    }

    /** Seções dos módulos. {@link #server} não é um deles. */
    public List<ConfigSection> sections() {
        return this.sections;
    }
}
