package com.terracore.shelter;

import com.terracore.config.ServerConfig;
import com.terracore.core.Hardship;
import com.terracore.core.ModEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Consequências da fumaça presa: aviso visível, tosse e, só com a exposição no máximo, sufocamento. */
public final class SmokeHazard {
    private static final double DAMAGE_PER_SECOND = 0.5;
    private static final double VISIBLE = 0.1;
    private static final int MAX_PARTICLES = 12;

    private SmokeHazard() {
    }

    /** Avança a exposição do jogador à fumaça do cômodo e devolve o novo valor, de 0 a 1. */
    public static double update(ServerPlayer player, ShelterState shelter, double seconds) {
        if (!ServerConfig.INSTANCE.shelter.isEnabled() || !Hardship.appliesTo(player)) {
            Hardship.release(player, ModEffects.SMOKE_INHALATION);
            return Shelters.updateSmoke(player, ShelterState.NONE, seconds);
        }
        double exposure = Shelters.updateSmoke(player, shelter, seconds);
        if (exposure < SmokeMath.COUGHING) {
            Hardship.release(player, ModEffects.SMOKE_INHALATION);
        } else {
            Hardship.hold(player, ModEffects.SMOKE_INHALATION, exposure < SmokeMath.CHOKING ? 0 : 1);
        }
        if (exposure >= SmokeMath.SUFFOCATING) {
            Hardship.hurt(player, Hardship.SMOKE, DAMAGE_PER_SECOND * seconds);
        }
        if (shelter.smoke() > 0 && exposure > VISIBLE) {
            Vec3 eyes = player.getEyePosition();
            player.level().sendParticles(ParticleTypes.SMOKE, eyes.x, eyes.y, eyes.z, (int) Math.ceil(exposure * MAX_PARTICLES), 1.5, 0.6, 1.5, 0.005);
        }
        return exposure;
    }
}
