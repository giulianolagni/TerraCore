package com.terracore.client;

import com.terracore.config.ClientConfig;
import net.minecraft.client.Minecraft;

/** Quantidade de partículas do mod, conforme a config e a opção de partículas do jogo. */
final class Particles {
    private Particles() {
    }

    /** Multiplicador da quantidade; zero com as partículas no mínimo. */
    static double density() {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> 0.5;
            case MINIMAL -> 0;
        } * ClientConfig.INSTANCE.visual.particleDensityMultiplier.getAsDouble();
    }
}
