package com.terracore.client;

import com.terracore.core.ModSounds;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Os sons contínuos do ambiente. Cada um segue o volume de uma categoria do jogo. */
enum AmbientTrack {
    CICADAS(ModSounds.SUMMER_CICADAS, SoundSource.AMBIENT),
    CRICKETS(ModSounds.SUMMER_CRICKETS, SoundSource.AMBIENT),
    BIRDS(ModSounds.SPRING_BIRDS, SoundSource.AMBIENT),
    ICE(ModSounds.WINTER_ICE, SoundSource.AMBIENT),
    WIND(ModSounds.HOWLING_WIND, SoundSource.WEATHER);

    final Supplier<SoundEvent> sound;
    final SoundSource source;

    AmbientTrack(Supplier<SoundEvent> sound, SoundSource source) {
        this.sound = sound;
        this.source = source;
    }
}
