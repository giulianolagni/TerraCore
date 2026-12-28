package com.terraviva;

import com.terraviva.agriculture.AgricultureModule;
import com.terraviva.almanac.AlmanacModule;
import com.terraviva.command.TerraVivaCommand;
import com.terraviva.config.ClientConfig;
import com.terraviva.config.ServerConfig;
import com.terraviva.core.ModEffects;
import com.terraviva.disaster.DisasterTicker;
import com.terraviva.ecology.EcologyModule;
import com.terraviva.engineering.EngineeringModule;
import com.terraviva.food.FoodModule;
import com.terraviva.forge.ForgeModule;
import com.terraviva.health.VitalsTicker;
import com.terraviva.season.SeasonTicker;
import com.terraviva.shelter.Shelters;
import com.terraviva.thermal.BodyTemperature;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

/** Ponto de entrada comum (cliente e servidor dedicado). */
@Mod(TerraViva.MOD_ID)
public final class TerraViva {
    public static final String MOD_ID = "terraviva";

    public TerraViva(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SYNCED, ServerConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);

        ModEffects.register(modBus);
        SeasonTicker.register(modBus);
        Shelters.register(modBus);
        BodyTemperature.register(modBus);
        FoodModule.register(modBus);
        AgricultureModule.register(modBus);
        ForgeModule.register(modBus);
        EngineeringModule.register(modBus);
        VitalsTicker.register(modBus);
        DisasterTicker.register(modBus);
        EcologyModule.register(modBus);
        AlmanacModule.register(modBus);
        NeoForge.EVENT_BUS.addListener(TerraVivaCommand::register);
    }

    /** Cria um {@link Identifier} no namespace do mod. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
