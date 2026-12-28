package com.terraviva.gametest;

import com.terraviva.config.ServerConfig;
import com.terraviva.config.section.ConfigSection;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.GameTest;

/** Verifica a config sincronizada dentro de um mundo em execução. */
@ForEachTest(idPrefix = "config_", groups = "config")
public final class ConfigGameTests {
    private ConfigGameTests() {
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "A config sincronizada está carregada e todos os módulos vêm ativados")
    static void syncedDefaults(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.assertTrue(ServerConfig.SPEC.isLoaded(), "config sincronizada não carregada");
            for (ConfigSection section : ServerConfig.INSTANCE.sections()) {
                helper.assertTrue(section.isEnabled(), "módulo desativado por padrão: " + section.name());
            }
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Desativar um módulo em tempo de execução tem efeito imediato e não afeta os demais")
    static void runtimeToggle(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE;
            config.disaster.enabled.set(false);
            try {
                helper.assertFalse(config.disaster.isEnabled(), "o toggle não teve efeito");
                helper.assertTrue(config.climate.isEnabled(), "o toggle afetou outro módulo");
            } finally {
                config.disaster.enabled.set(true);
            }
            helper.succeed();
        });
    }
}
