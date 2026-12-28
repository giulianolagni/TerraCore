package com.terracore.engineering;

import com.terracore.config.ClientConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/** Som e partículas dos blocos deste módulo, só no cliente e sempre conforme a config visual do jogador. */
final class MachineFx {
    private MachineFx() {
    }

    static void sound(Level level, BlockPos pos, RandomSource random, SoundEvent sound, int interval, float pitch) {
        var visual = ClientConfig.INSTANCE.visual;
        float volume = visual.isEnabled() ? (float) visual.ambientSoundMultiplier.getAsDouble() : 0;
        if (volume > 0 && random.nextInt(interval) == 0) {
            level.playLocalSound(pos, sound, SoundSource.BLOCKS, volume, pitch, false);
        }
    }

    /** Solta em média {@code amount} partículas em um quadrado de lado {@code spread} centrado no bloco. */
    static void particles(Level level, BlockPos pos, RandomSource random, ParticleOptions particle, double amount, double height, double spread, double rise) {
        var visual = ClientConfig.INSTANCE.visual;
        int count = visual.isEnabled() ? (int) (amount * visual.particleDensityMultiplier.getAsDouble() + random.nextDouble()) : 0;
        for (int i = 0; i < count; i++) {
            level.addParticle(particle, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * spread, pos.getY() + height,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * spread, 0, rise, 0);
        }
    }
}
