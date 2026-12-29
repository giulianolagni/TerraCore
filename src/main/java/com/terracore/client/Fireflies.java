package com.terracore.client;

import com.terracore.climate.Climate;
import com.terracore.config.ClientConfig;
import com.terracore.ecology.EcologyModule;
import com.terracore.season.Season;
import com.terracore.season.Seasons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

/** Vaga-lumes nas noites quentes de verão, perto do chão de florestas e pântanos. */
final class Fireflies {
    private static final int RANGE = 20;
    private static final int MAX_HEIGHT = 4;
    /** Cada vaga-lume vive cerca de 12 segundos, então isto mantém por volta de 60 em cena. */
    private static final double PER_TICK = 0.25;

    private Fireflies() {
    }

    static void tick(ClientLevel level) {
        var config = ClientConfig.INSTANCE.visual;
        if (!config.isEnabled() || !config.fireflies.getAsBoolean() || !Seasons.get(level).is(Season.SUMMER)) {
            return;
        }
        double nightness = FogMath.nightness(level.getOverworldClockTime());
        double chance = PER_TICK * Particles.density();
        RandomSource random = level.getRandom();
        // Acima de 1, a parte inteira surge sempre e a fração vira chance.
        int count = (int) chance + (random.nextDouble() < chance % 1 ? 1 : 0);
        if (nightness <= 0 || count == 0) {
            return;
        }
        BlockPos camera = Minecraft.getInstance().gameRenderer.mainCamera().blockPosition();
        for (int i = 0; i < count; i++) {
            int x = camera.getX() + random.nextIntBetweenInclusive(-RANGE, RANGE);
            int z = camera.getZ() + random.nextIntBetweenInclusive(-RANGE, RANGE);
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, ground + random.nextInt(MAX_HEIGHT), z);
            if (Math.abs(ground - camera.getY()) <= RANGE && level.getBlockState(pos).isAir() && level.getBiome(pos).is(EcologyModule.FIREFLIES)
                    && random.nextDouble() < MicroEffectMath.fireflies(nightness, level.getRainLevel(1), Climate.airTemperature(level, pos))) {
                level.addParticle(ParticleTypes.FIREFLY, x + random.nextDouble(), pos.getY() + random.nextDouble(), z + random.nextDouble(), 0, 0, 0);
            }
        }
    }
}
