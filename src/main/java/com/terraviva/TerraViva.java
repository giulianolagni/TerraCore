package com.terraviva;

import com.terraviva.command.TerraVivaCommand;
import com.terraviva.config.ClientConfig;
import com.terraviva.config.ServerConfig;
import com.terraviva.season.SeasonTicker;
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

        SeasonTicker.register(modBus);
        NeoForge.EVENT_BUS.addListener(TerraVivaCommand::register);
    }

    /** Cria um {@link Identifier} no namespace do mod. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
