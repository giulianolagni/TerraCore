package com.terraviva;

import com.terraviva.config.ClientConfig;
import com.terraviva.config.ServerConfig;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/** Ponto de entrada comum (cliente e servidor dedicado). */
@Mod(TerraViva.MOD_ID)
public final class TerraViva {
    public static final String MOD_ID = "terraviva";

    public TerraViva(ModContainer container) {
        container.registerConfig(ModConfig.Type.SYNCED, ServerConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    /** Cria um {@link Identifier} no namespace do mod. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
