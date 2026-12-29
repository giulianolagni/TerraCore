package com.terracore.gametest;

import com.terracore.config.ServerConfig;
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
 * GameTests. Não entra no jar do TerraCore.
 */
@Mod(TerraCoreGameTests.MOD_ID)
public final class TerraCoreGameTests {
    public static final String MOD_ID = "terracore_gametest";

    public TerraCoreGameTests(IEventBus modBus, ModContainer container) {
        FrameworkConfiguration.builder(Identifier.fromNamespaceAndPath(MOD_ID, "tests"))
                .setDumpers(new DefaultLogSummaryDumper())
                .onMissingDescription(MissingDescriptionAction.ERROR)
                .build()
                .create()
                .init(modBus, container);
        OtherModContent.register(modBus);
        // O servidor de testes percorre dias inteiros: sem isto, um desastre natural começaria no meio de outros testes.
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            ServerConfig.INSTANCE.disaster.frequencyMultiplier.set(0.0);
            // Os jogadores de teste entram no mundo como os outros, e o livro ocuparia a mão deles.
            ServerConfig.INSTANCE.season.giveAlmanacOnFirstJoin.set(false);
            // Quase nenhum teste tem jogadores, e o relógio precisa andar mesmo assim.
            ServerConfig.INSTANCE.server.pauseWhenEmpty.set(false);
            // Uma muda brotando sozinha mudaria o chão de outros testes.
            ServerConfig.INSTANCE.ecology.wildRegrowthMultiplier.set(0.0);
        });
    }
}
