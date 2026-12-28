package com.terracore.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.TerraCore;
import com.terracore.config.section.ConfigSection;
import com.terracore.season.Season;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Verifica que o NeoForge carrega a config sincronizada quando um servidor real inicia. */
@ExtendWith(EphemeralTestServerProvider.class)
class SyncedConfigLoadingTest {
    @Test
    void serverStartLoadsSyncedConfig(MinecraftServer server) {
        assertTrue(server.isRunning());
        assertTrue(ModList.get().isLoaded(TerraCore.MOD_ID));
        assertTrue(ServerConfig.SPEC.isLoaded());
        assertTrue(ServerConfig.INSTANCE.sections().stream().allMatch(ConfigSection::isEnabled));
        assertEquals(24, ServerConfig.INSTANCE.season.daysPerSeason.getAsInt());
        assertEquals(Season.SPRING, ServerConfig.INSTANCE.season.startingSeason.get());
        assertEquals(0.25, ServerConfig.INSTANCE.agriculture.outOfSeasonGrowthMultiplier.getAsDouble());
    }
}
