package com.terraviva.gametest;

import com.terraviva.config.ServerConfig;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.testframework.conf.FrameworkConfiguration;
import net.neoforged.testframework.conf.MissingDescriptionAction;
import net.neoforged.testframework.summary.DefaultLogSummaryDumper;

/**
 * Mod de desenvolvimento que coleta os métodos anotados com {@code @TestHolder} deste source set e os registra como
 * GameTests. Não entra no jar do TerraViva.
 */
@Mod(TerraVivaGameTests.MOD_ID)
public final class TerraVivaGameTests {
    public static final String MOD_ID = "terraviva_gametest";

    public TerraVivaGameTests(IEventBus modBus, ModContainer container) {
        FrameworkConfiguration.builder(Identifier.fromNamespaceAndPath(MOD_ID, "tests"))
                .setDumpers(new DefaultLogSummaryDumper())
                .onMissingDescription(MissingDescriptionAction.ERROR)
                .build()
                .create()
                .init(modBus, container);
        // O servidor de testes percorre dias inteiros: sem isto, um desastre natural começaria no meio de outros testes.
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            ServerConfig.INSTANCE.disaster.frequencyMultiplier.set(0.0);
            // Os jogadores de teste entram no mundo como os outros, e o livro ocuparia a mão deles.
            ServerConfig.INSTANCE.season.giveAlmanacOnFirstJoin.set(false);
        });
    }
}
