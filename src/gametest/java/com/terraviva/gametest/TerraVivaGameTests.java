package com.terraviva.gametest;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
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
    }
}
