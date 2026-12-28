package com.terracore.client;

import com.terracore.climate.ExtremeWeather;
import com.terracore.climate.Wind;
import com.terracore.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/** Uivo contínuo do vento, que acompanha as rajadas e abafa em lugares fechados. Para sozinho quando o vento acaba. */
final class WindSound extends AbstractTickableSoundInstance {
    private static final double VOLUME_PER_SPEED = 0.45;
    private static final double INDOORS = 0.2;
    private static final float CHANGE_PER_TICK = 0.05F;

    WindSound() {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
        this.looping = true;
        this.delay = 0;
        this.volume = 0;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
    }

    /** O som começa mudo e aumenta aos poucos. */
    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        @Nullable ClientLevel level = Minecraft.getInstance().level;
        var config = ClientConfig.INSTANCE.visual;
        Wind wind = level == null || !config.isEnabled() ? Wind.CALM : ExtremeWeather.wind(level);
        if (wind.speed() == 0) {
            this.stop();
            return;
        }
        double muffling = INDOORS + (1 - INDOORS) * DisasterEffects.exposure();
        float target = (float) Math.clamp(wind.speed() * VOLUME_PER_SPEED * muffling * config.ambientSoundMultiplier.getAsDouble(), 0, 1);
        this.volume += (target - this.volume) * CHANGE_PER_TICK;
        this.pitch = 0.7F + 0.2F * (float) wind.speed();
    }
}
