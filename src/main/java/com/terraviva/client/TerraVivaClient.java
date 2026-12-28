package com.terraviva.client;

import com.terraviva.TerraViva;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Ponto de entrada exclusivo do cliente. Não é carregado em servidores dedicados. */
@Mod(value = TerraViva.MOD_ID, dist = Dist.CLIENT)
public final class TerraVivaClient {
    public TerraVivaClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
