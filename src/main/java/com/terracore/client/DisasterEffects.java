package com.terracore.client;

import com.terracore.climate.Climate;
import com.terracore.climate.ExtremeWeather;
import com.terracore.climate.Wind;
import com.terracore.config.ClientConfig;
import com.terracore.disaster.ActiveDisaster;
import com.terracore.disaster.DisasterType;
import com.terracore.disaster.Disasters;
import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jspecify.annotations.Nullable;

/** O que se vê e ouve durante um desastre: neblina, partículas ao vento, som e balanço da câmera. */
final class DisasterEffects {
    private static final double FOG_CHANGE_PER_TICK = 0.08;
    private static final float START_FRACTION = 0.1F;
    private static final float TINT_STRENGTH = 0.7F;

    private static final int PARTICLES = 24;
    private static final int PARTICLE_RANGE = 14;
    private static final double SWAY_DEGREES = 0.35;

    /** O evento cuja neblina está na tela; continua o mesmo enquanto ela se dissipa. */
    private static @Nullable DisasterType fogType;
    private static double fogDensity;
    private static double lastFogDensity;
    /** Quanto a câmera está ao ar livre, suavizado. */
    private static double exposure;
    private static @Nullable WindSound sound;

    private DisasterEffects() {
    }

    static void tick(ClientLevel level) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos camera = minecraft.gameRenderer.mainCamera().blockPosition();
        double outdoors = FogMath.outdoors(level.getBrightness(LightLayer.SKY, camera));
        exposure += (outdoors - exposure) * FOG_CHANGE_PER_TICK;

        Optional<ActiveDisaster> active = Disasters.get(level).active();
        double target = 0;
        if (active.isPresent()) {
            fogType = active.get().type();
            target = outdoors * FogMath.density(fogType, Disasters.strength(level, fogType), level.getOverworldClockTime());
        }
        lastFogDensity = fogDensity;
        fogDensity += (target - fogDensity) * FOG_CHANGE_PER_TICK;

        if (!ClientConfig.INSTANCE.visual.isEnabled()) {
            return;
        }
        Wind wind = ExtremeWeather.wind(level);
        active.ifPresent(event -> spawnParticles(level, camera, event.type(), wind));
        if (wind.speed() > 0 && (sound == null || sound.isStopped())) {
            sound = new WindSound();
            minecraft.getSoundManager().play(sound);
        }
    }

    static void clear() {
        fogType = null;
        fogDensity = 0;
        lastFogDensity = 0;
        exposure = 0;
        sound = null;
    }

    static double exposure() {
        return exposure;
    }

    private static double fogDensity(float partialTick) {
        var config = ClientConfig.INSTANCE.visual;
        return config.isEnabled() ? Mth.lerp(partialTick, lastFogDensity, fogDensity) * config.disasterFogMultiplier.getAsDouble() : 0;
    }

    /** Só aproxima a neblina atmosférica. Na água, na lava ou com Cegueira, o jogo já tem a própria. */
    static void onRenderFog(ViewportEvent.RenderFog event) {
        double density = fogDensity(event.getPartialTick());
        if (fogType == null || density <= 0 || !(event.getEnvironment() instanceof AtmosphericFogEnvironment)) {
            return;
        }
        float visibility = FogMath.visibility(fogType);
        FogData fog = event.getFogData();
        // Além da distância de renderização não há o que encobrir; partir dela torna a mudança visível desde o começo.
        float end = FogMath.shorten(Math.min(fog.environmentalEnd, fog.renderDistanceEnd), visibility, density);
        fog.environmentalStart = Math.min(fog.environmentalStart, Mth.lerp((float) density, fog.environmentalStart, end * START_FRACTION));
        fog.environmentalEnd = Math.min(fog.environmentalEnd, end);
        fog.skyEnd = FogMath.shorten(fog.skyEnd, visibility, density);
        fog.cloudEnd = FogMath.shorten(fog.cloudEnd, visibility, density);
    }

    /** Tinge a neblina sem mudar o brilho dela: a noite continua escura. */
    static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float amount = (float) fogDensity(event.getPartialTick()) * TINT_STRENGTH;
        if (fogType == null || amount <= 0 || event.getCamera().getFogType() != FogType.NONE || isBlinded(event.getCamera())) {
            return;
        }
        int tint = switch (fogType) {
            case MONSOON -> 0xC4CEDC;
            case HEAT_WAVE -> 0xFFEBC4;
            case GALE -> 0xDDE2E4;
            case BLIZZARD -> 0xF4F8FF;
        };
        float brightness = Math.max(event.getRed(), Math.max(event.getGreen(), event.getBlue())) / 255;
        event.setRed(Mth.lerp(amount, event.getRed(), (tint >> 16 & 0xFF) * brightness));
        event.setGreen(Mth.lerp(amount, event.getGreen(), (tint >> 8 & 0xFF) * brightness));
        event.setBlue(Mth.lerp(amount, event.getBlue(), (tint & 0xFF) * brightness));
    }

    private static boolean isBlinded(Camera camera) {
        return camera.entity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS));
    }

    /** O vento forte balança a câmera de quem está ao ar livre. */
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        var config = ClientConfig.INSTANCE.visual;
        @Nullable ClientLevel level = Minecraft.getInstance().level;
        double multiplier = config.cameraShakeMultiplier.getAsDouble();
        if (level == null || multiplier == 0 || !config.isEnabled()) {
            return;
        }
        double sway = ExtremeWeather.wind(level).speed() * exposure * SWAY_DEGREES * multiplier;
        if (sway > 0) {
            // O resto da divisão mantém a precisão em mundos antigos; o salto a cada hora de jogo é imperceptível.
            double time = level.getGameTime() % 72000 + event.getPartialTick();
            event.setRoll((float) (event.getRoll() + Math.sin(time * 0.31) * sway));
            event.setPitch((float) (event.getPitch() + Math.sin(time * 0.23) * sway * 0.5));
        }
    }

    private static void spawnParticles(ClientLevel level, BlockPos camera, DisasterType type, Wind wind) {
        @Nullable ParticleOptions particle = switch (type) {
            case BLIZZARD -> ParticleTypes.SNOWFLAKE;
            case GALE -> ParticleTypes.WHITE_ASH;
            case MONSOON, HEAT_WAVE -> null;
        };
        if (particle == null) {
            return;
        }
        double density = switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> 0.5;
            case MINIMAL -> 0;
        } * ClientConfig.INSTANCE.visual.particleDensityMultiplier.getAsDouble();
        RandomSource random = level.getRandom();
        int count = (int) (PARTICLES * density * Math.min(1, wind.speed()));
        for (int i = 0; i < count; i++) {
            BlockPos pos = camera.offset(random.nextIntBetweenInclusive(-PARTICLE_RANGE, PARTICLE_RANGE),
                    random.nextIntBetweenInclusive(-4, 8), random.nextIntBetweenInclusive(-PARTICLE_RANGE, PARTICLE_RANGE));
            if (Climate.isUnderOpenSky(level, pos)) {
                level.addParticle(particle, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(),
                        wind.directionX() * wind.speed(), -0.05, wind.directionZ() * wind.speed());
            }
        }
    }
}
