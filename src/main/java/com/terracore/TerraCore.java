package com.terracore;

import com.terracore.agriculture.AgricultureModule;
import com.terracore.almanac.AlmanacModule;
import com.terracore.atlas.AtlasModule;
import com.terracore.climate.PrecipitationCycle;
import com.terracore.command.TerraCoreCommand;
import com.terracore.config.ClientConfig;
import com.terracore.config.ServerConfig;
import com.terracore.core.CryogenicCore;
import com.terracore.core.ModEffects;
import com.terracore.core.ModSounds;
import com.terracore.disaster.DisasterTicker;
import com.terracore.ecology.EcologyModule;
import com.terracore.engineering.EngineeringModule;
import com.terracore.expedition.ExpeditionModule;
import com.terracore.food.FoodModule;
import com.terracore.forge.ForgeModule;
import com.terracore.guide.GuideModule;
import com.terracore.health.VitalsTicker;
import com.terracore.instrument.InstrumentContent;
import com.terracore.lens.LensModule;
import com.terracore.livestock.LivestockModule;
import com.terracore.season.SeasonTicker;
import com.terracore.shelter.Shelters;
import com.terracore.thermal.BodyTemperature;
import com.terracore.village.VillageModule;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

/** Ponto de entrada comum (cliente e servidor dedicado). */
@Mod(TerraCore.MOD_ID)
public final class TerraCore {
    public static final String MOD_ID = "terracore";

    public TerraCore(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SYNCED, ServerConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);

        ModEffects.register(modBus);
        ModSounds.register(modBus);
        CryogenicCore.register(modBus);
        SeasonTicker.register(modBus);
        PrecipitationCycle.register();
        Shelters.register(modBus);
        BodyTemperature.register(modBus);
        FoodModule.register(modBus);
        AgricultureModule.register(modBus);
        ForgeModule.register(modBus);
        EngineeringModule.register(modBus);
        VitalsTicker.register(modBus);
        DisasterTicker.register(modBus);
        EcologyModule.register(modBus);
        LivestockModule.register(modBus);
        VillageModule.register(modBus);
        ExpeditionModule.register(modBus);
        InstrumentContent.register(modBus);
        AlmanacModule.register(modBus);
        GuideModule.register(modBus);
        LensModule.register(modBus);
        AtlasModule.register(modBus);
        NeoForge.EVENT_BUS.addListener(TerraCoreCommand::register);
    }

    /** Cria um {@link Identifier} no namespace do mod. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
