package com.terracore.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;

/** Um som do ambiente que se repete em volta do jogador. Começa mudo, acompanha o volume pedido e para sozinho no silêncio. */
final class AmbientLoop extends AbstractTickableSoundInstance {
    private static final float CHANGE_PER_TICK = 0.05F;
    private static final float SILENCE = 0.004F;

    private final AmbientTrack track;

    AmbientLoop(AmbientTrack track) {
        super(track.sound.get(), track.source, SoundInstance.createUnseededRandom());
        this.track = track;
        this.looping = true;
        this.delay = 0;
        this.volume = 0;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        float target = Ambience.volume(this.track);
        this.volume += (target - this.volume) * CHANGE_PER_TICK;
        this.pitch += (Ambience.pitch(this.track) - this.pitch) * CHANGE_PER_TICK;
        if (target == 0 && this.volume < SILENCE) {
            this.stop();
        }
    }
}
