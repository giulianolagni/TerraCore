package com.terracore.client;

import com.terracore.climate.Climate;
import com.terracore.climate.ExtremeWeather;
import com.terracore.climate.GroundLevel;
import com.terracore.config.ClientConfig;
import com.terracore.config.section.VisualConfig;
import com.terracore.ecology.EcologyModule;
import com.terracore.health.VitalsPayload;
import com.terracore.season.SeasonState;
import com.terracore.season.Seasons;
import com.terracore.shelter.SoundMuffling;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/** Sons da estação e do vento em volta do jogador, abafados pelo abrigo em que ele está. */
final class Ambience {
    /** O ambiente muda devagar: não é preciso medi-lo a cada tick. */
    private static final int UPDATE_INTERVAL = 10;

    private static final Map<AmbientTrack, Float> VOLUMES = new EnumMap<>(AmbientTrack.class);
    private static final Map<AmbientTrack, AmbientLoop> PLAYING = new EnumMap<>(AmbientTrack.class);
    private static double wind;
    private static int ticks;

    private Ambience() {
    }

    static void tick(ClientLevel level) {
        if (ticks++ % UPDATE_INTERVAL != 0) {
            return;
        }
        update(level);
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        VOLUMES.forEach((track, volume) -> {
            @Nullable AmbientLoop loop = PLAYING.get(track);
            // Trocar de idioma ou de pacote de recursos cala tudo, e então o som recomeça.
            if (volume > 0 && (loop == null || !sounds.isActive(loop))) {
                AmbientLoop started = new AmbientLoop(track);
                PLAYING.put(track, started);
                sounds.play(started);
            }
        });
    }

    static void clear() {
        VOLUMES.clear();
        PLAYING.clear();
        wind = 0;
        ticks = 0;
    }

    static float volume(AmbientTrack track) {
        return VOLUMES.getOrDefault(track, 0F);
    }

    static float pitch(AmbientTrack track) {
        return AmbienceMath.pitch(track, wind);
    }

    private static void update(ClientLevel level) {
        var config = ClientConfig.INSTANCE.visual;
        if (!config.isEnabled() || !config.ambientSounds.getAsBoolean()) {
            VOLUMES.clear();
            return;
        }
        BlockPos ears = Minecraft.getInstance().gameRenderer.mainCamera().blockPosition();
        AmbienceMath.Scene scene = sceneAt(level, ears);
        wind = scene.wind();
        double audible = audible(level, ears, config);
        for (AmbientTrack track : AmbientTrack.values()) {
            int slider = (track == AmbientTrack.WIND ? config.windVolume : config.seasonalVolume).getAsInt();
            double volume = AmbienceMath.volume(track, scene) * audible * slider / 100 * config.ambientSoundMultiplier.getAsDouble();
            VOLUMES.put(track, (float) Math.clamp(volume, 0, 1));
        }
    }

    private static AmbienceMath.Scene sceneAt(ClientLevel level, BlockPos pos) {
        SeasonState season = Seasons.get(level);
        Holder<Biome> biome = level.getBiome(pos);
        return new AmbienceMath.Scene(season.active() ? season.phase().season() : null, FogMath.nightness(level.getOverworldClockTime()),
                level.getRainLevel(1), Climate.airTemperature(level, pos), ExtremeWeather.wind(level).speed(),
                biome.is(EcologyModule.CHIRPING_INSECTS), biome.is(EcologyModule.SONGBIRDS));
    }

    /** O servidor diz se o jogador está em um cômodo fechado; a luz e a profundidade cobrem o resto. */
    private static double audible(ClientLevel level, BlockPos ears, VisualConfig config) {
        @Nullable VitalsPayload vitals = ClientVitals.inAnyMode();
        return SoundMuffling.audible(vitals != null && vitals.enclosed(), vitals != null && vitals.ventilated(),
                level.getBrightness(LightLayer.SKY, ears), GroundLevel.depth(level, ears), config.shelterMuffling.getAsInt() / 100.0);
    }
}
