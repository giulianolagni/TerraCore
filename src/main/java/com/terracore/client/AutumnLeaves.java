package com.terracore.client;

import com.terracore.climate.ExtremeWeather;
import com.terracore.climate.Wind;
import com.terracore.config.ClientConfig;
import com.terracore.season.SeasonState;
import com.terracore.season.Seasons;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Folhas caindo e rajadas de vento no outono. Somam-se às partículas que as folhas do jogo já soltam. */
final class AutumnLeaves {
    private static final int HORIZONTAL_RANGE = 20;
    private static final int RANGE_BELOW = 10;
    private static final int RANGE_ABOVE = 16;
    /** Posições sorteadas por tick. Só as que caem em folhas soltam partícula, em geral poucas por cento. */
    private static final int CALM_SAMPLES = 40;
    private static final int GUST_SAMPLES = 260;
    private static final double WIND_SPEED = 0.22;
    private static final double FALL_SPEED = 0.03;

    /** Árvores que perdem as folhas e têm partícula própria; as demais usam a cor do bloco. */
    private static final Map<Block, ParticleOptions> OWN_PARTICLES = Map.of(
            Blocks.CHERRY_LEAVES, ParticleTypes.CHERRY_LEAVES,
            Blocks.PALE_OAK_LEAVES, ParticleTypes.PALE_OAK_LEAVES,
            Blocks.RED_POPLAR_LEAVES, ParticleTypes.RED_POPLAR_LEAVES,
            Blocks.ORANGE_POPLAR_LEAVES, ParticleTypes.ORANGE_POPLAR_LEAVES,
            Blocks.YELLOW_POPLAR_LEAVES, ParticleTypes.YELLOW_POPLAR_LEAVES);

    private static WindGusts gusts = new WindGusts();
    private static Wind wind = Wind.CALM;
    /** Se a rajada atual ainda não fez som. O som sai da primeira folha atingida. */
    private static boolean soundPending;

    private AutumnLeaves() {
    }

    /** Vento que leva as folhas agora: o do vendaval ou a brisa do outono. */
    static Wind wind() {
        return wind;
    }

    static void tick(ClientLevel level) {
        SeasonState state = Seasons.get(level);
        var config = ClientConfig.INSTANCE.visual;
        double intensity = state.active() && config.isEnabled() ? WindGusts.autumnIntensity(state.date().yearProgress()) : 0;
        if (intensity == 0) {
            wind = Wind.CALM;
            return;
        }
        RandomSource random = level.getRandom();
        soundPending |= gusts.tick(intensity, random);
        // Um vendaval arrasta as folhas junto com tudo o mais.
        Wind storm = ExtremeWeather.wind(level);
        wind = storm.speed() > 0 ? storm : new Wind(gusts.direction(), WIND_SPEED * gusts.strength());
        double strength = Math.min(1, wind.speed() / WIND_SPEED);

        Minecraft minecraft = Minecraft.getInstance();
        double density = switch (minecraft.options.particles().get()) {
            case ALL -> config.particleDensityMultiplier.getAsDouble();
            case DECREASED -> config.particleDensityMultiplier.getAsDouble() / 2;
            case MINIMAL -> 0;
        };
        BlockPos camera = BlockPos.containing(minecraft.gameRenderer.mainCamera().position());
        int samples = (int) ((CALM_SAMPLES + GUST_SAMPLES * strength) * intensity * density);
        for (int i = 0; i < samples; i++) {
            BlockPos pos = camera.offset(
                    random.nextIntBetweenInclusive(-HORIZONTAL_RANGE, HORIZONTAL_RANGE),
                    random.nextIntBetweenInclusive(-RANGE_BELOW, RANGE_ABOVE),
                    random.nextIntBetweenInclusive(-HORIZONTAL_RANGE, HORIZONTAL_RANGE));
            @Nullable ParticleOptions leaf = fallingLeaf(level, pos);
            if (leaf != null && level.getBlockState(pos.below()).isAir()) {
                dropLeaf(minecraft, pos, leaf, random);
                playGust(level, pos, random);
            }
        }
    }

    static void clear() {
        gusts = new WindGusts();
        wind = Wind.CALM;
        soundPending = false;
    }

    private static @Nullable ParticleOptions fallingLeaf(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.OAK_LEAVES) || state.is(Blocks.DARK_OAK_LEAVES) || state.is(Blocks.BIRCH_LEAVES)) {
            return ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, level.getClientLeafTintColor(pos));
        }
        return OWN_PARTICLES.get(state.getBlock());
    }

    private static void dropLeaf(Minecraft minecraft, BlockPos pos, ParticleOptions leaf, RandomSource random) {
        @Nullable Particle particle = minecraft.particleEngine.createParticle(leaf,
                pos.getX() + random.nextDouble(), pos.getY() - 0.05, pos.getZ() + random.nextDouble(), 0, 0, 0);
        double speed = wind.speed() * (0.6 + 0.4 * random.nextDouble());
        if (particle != null && speed > 0) {
            particle.setParticleSpeed(wind.directionX() * speed, -FALL_SPEED, wind.directionZ() * speed);
        }
    }

    private static void playGust(ClientLevel level, BlockPos pos, RandomSource random) {
        if (!soundPending) {
            return;
        }
        soundPending = false;
        float volume = (float) (0.7 * ClientConfig.INSTANCE.visual.ambientSoundMultiplier.getAsDouble());
        if (volume > 0) {
            level.playLocalSound(pos, SoundEvents.POPLAR_LEAVES_AMBIENT, SoundSource.AMBIENT, volume, 0.8F + 0.2F * random.nextFloat(), false);
        }
    }
}
