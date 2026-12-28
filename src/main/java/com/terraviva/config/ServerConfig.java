package com.terraviva.config;

import com.terraviva.config.section.AgricultureConfig;
import com.terraviva.config.section.ClimateConfig;
import com.terraviva.config.section.ConfigSection;
import com.terraviva.config.section.DisasterConfig;
import com.terraviva.config.section.EcologyConfig;
import com.terraviva.config.section.EngineeringConfig;
import com.terraviva.config.section.FoodConfig;
import com.terraviva.config.section.ForgeConfig;
import com.terraviva.config.section.HealthConfig;
import com.terraviva.config.section.SeasonConfig;
import com.terraviva.config.section.ShelterConfig;
import com.terraviva.config.section.ThermalConfig;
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

    private final List<ConfigSection> sections;

    private ServerConfig(ModConfigSpec.Builder builder) {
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
        this.sections = List.of(this.season, this.climate, this.shelter, this.food, this.agriculture,
                this.forge, this.disaster, this.thermal, this.engineering, this.ecology, this.health);
    }

    public List<ConfigSection> sections() {
        return this.sections;
    }
}
